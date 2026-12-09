package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.Slug;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketType;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.TicketRepository;
import io.prosperr.assignment.domain.port.TicketTypeRepository;
import io.prosperr.assignment.domain.port.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AgentService {

    private final AgentRepository agents;
    private final TicketTypeRepository ticketTypes;
    private final UserRepository users;
    private final TicketRepository tickets;
    private final TicketMoves moves;
    private final Clock clock;

    public AgentService(
            AgentRepository agents,
            TicketTypeRepository ticketTypes,
            UserRepository users,
            TicketRepository tickets,
            TicketMoves moves,
            Clock clock) {
        this.agents = agents;
        this.ticketTypes = ticketTypes;
        this.users = users;
        this.tickets = tickets;
        this.moves = moves;
        this.clock = clock;
    }

    /** Empty {@code handles}: every type. Specialties come from the agent's teams, not from here. */
    public Agent create(String agentId, String name, String email, Set<String> handles) {
        Slug.require(agentId, "Agent");
        if (agents.get(agentId).isPresent()) {
            throw new AlreadyExistsException("Agent '" + agentId + "' already exists");
        }
        checkTicketTypes(handles);
        Agent agent = new Agent(agentId, name, email, true, handles);
        agents.add(agent, Instant.now(clock));
        return agent;
    }

    @Transactional(readOnly = true)
    public List<Agent> listAll() {
        return agents.listAll();
    }

    @Transactional(readOnly = true)
    public Agent get(String agentId) {
        return require(agentId);
    }

    /** Null fields are left as they are. */
    public Agent update(String agentId, String name, String email, Boolean active, Set<String> handles) {
        Agent current = require(agentId);
        if (handles != null) {
            checkTicketTypes(handles);
        }
        Agent updated = new Agent(
                agentId,
                Objects.requireNonNullElse(name, current.name()),
                email != null ? email : current.email(),
                Objects.requireNonNullElse(active, current.active()),
                Objects.requireNonNullElse(handles, current.ticketTypes()),
                current.specialties());
        save(current, updated);
        return updated;
    }

    /** Deactivate or reactivate. Returns what happened to their not-started tickets. */
    public TicketMoves.Moved setActive(String agentId, boolean active) {
        Agent current = require(agentId);
        return save(current, new Agent(agentId, current.name(), current.email(), active, current.ticketTypes()));
    }

    /** Whether the agent can be deleted for good: never had a ticket, and has no login. */
    @Transactional(readOnly = true)
    public boolean canDelete(String agentId) {
        return !agents.hasHistory(agentId) && !users.agentHasLogin(agentId);
    }

    public Agent delete(String agentId) {
        Agent agent = require(agentId);
        if (agents.hasHistory(agentId)) {
            throw new InvalidRequestException(
                    agent.name() + " has tickets in the log, so they can't be deleted. Deactivate them instead");
        }
        if (users.agentHasLogin(agentId)) {
            throw new InvalidRequestException(agent.name() + " has a login. Delete that on the Users page first");
        }
        agents.delete(agentId);
        return agent;
    }

    /** Someone being deactivated hands on their not-started tickets, and must have no started ones. */
    private TicketMoves.Moved save(Agent current, Agent updated) {
        boolean deactivating = current.active() && !updated.active();
        if (deactivating) {
            List<String> started = tickets.openFor(List.of(current.id())).stream()
                    .filter(ticket -> ticket.status().isStarted())
                    .map(Ticket::id)
                    .toList();
            if (!started.isEmpty()) {
                throw new InvalidRequestException(current.name() + " has started tickets: "
                        + String.join(", ", started) + ". Re-assign or finish them first");
            }
        }
        agents.update(updated);
        if (!current.active() && updated.active()) {
            agents.markBack(current.id(), Instant.now(clock));
        }
        return deactivating
                ? moves.moveNotStarted(current.id(), null, "re-assigned: " + updated.name() + " was deactivated")
                : new TicketMoves.Moved(0, 0);
    }

    /**
     * Which other ticket types they take as a generalist, one choice per type. Their teams' types always count.
     * Handling every type is stored as "every type", so new types are included too. Handling none is refused.
     */
    public Agent setSkills(String agentId, Map<String, Agent.Skill> skills) {
        Set<String> handles = new HashSet<>(require(agentId).specialties());
        skills.forEach((type, skill) -> {
            if (skill != Agent.Skill.NO) {
                handles.add(type);
            }
        });
        if (handles.isEmpty()) {
            throw new InvalidRequestException("They need to handle at least one ticket type");
        }
        boolean everyType = ticketTypes.listAll().stream()
                .filter(TicketType::active)
                .allMatch(type -> handles.contains(type.code()));
        return update(agentId, null, null, null, everyType ? Set.of() : handles);
    }

    private Agent require(String agentId) {
        return agents.get(agentId).orElseThrow(() -> NotFoundException.of("Agent", agentId));
    }

    private void checkTicketTypes(Set<String> codes) {
        Set<String> known = ticketTypes.listAll().stream()
                .filter(TicketType::active)
                .map(TicketType::code)
                .collect(Collectors.toCollection(TreeSet::new));
        Set<String> unknown = new TreeSet<>(codes);
        unknown.removeAll(known);
        if (!unknown.isEmpty()) {
            throw new InvalidRequestException(
                    "Unknown ticket types: " + String.join(", ", unknown),
                    Map.of("known_ticket_types", List.copyOf(known)));
        }
    }
}
