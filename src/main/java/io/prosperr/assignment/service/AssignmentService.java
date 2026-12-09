package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.AssignmentStatus;
import io.prosperr.assignment.domain.Availability.Candidates;
import io.prosperr.assignment.domain.Availability.Skip;
import io.prosperr.assignment.domain.Availability;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.NoAvailableAgentException;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.OwnerChange;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketStatus;
import io.prosperr.assignment.domain.TicketType;
import io.prosperr.assignment.domain.TimeWindow;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.AssignmentRepository;
import io.prosperr.assignment.domain.port.ClientRepository;
import io.prosperr.assignment.domain.port.TicketRepository;
import io.prosperr.assignment.domain.port.TicketTypeRepository;
import io.prosperr.assignment.strategy.Pick;
import io.prosperr.assignment.strategy.StrategyRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Every change of owner goes through here, under the client's row lock: a new ticket from the main app, a
 * not-started ticket moving off someone on leave, and a pick by hand from the Queue. Each one is written to the log.
 */
@Service
public class AssignmentService {

    private final ClientRepository clients;
    private final AgentRepository agents;
    private final AwayNow away;
    private final TicketTypeRepository ticketTypes;
    private final AssignmentRepository assignments;
    private final TicketRepository tickets;
    private final NotificationService notifications;
    private final StrategyRegistry strategies;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public AssignmentService(
            ClientRepository clients,
            AgentRepository agents,
            AwayNow away,
            TicketTypeRepository ticketTypes,
            AssignmentRepository assignments,
            TicketRepository tickets,
            NotificationService notifications,
            StrategyRegistry strategies,
            ApplicationEventPublisher events,
            Clock clock) {
        this.clients = clients;
        this.agents = agents;
        this.away = away;
        this.ticketTypes = ticketTypes;
        this.assignments = assignments;
        this.tickets = tickets;
        this.notifications = notifications;
        this.strategies = strategies;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Nobody available: the attempt is logged, the ticket waits in the Queue (ops are told once),
     * and the exception says so. It doesn't roll the transaction back. A retry while it waits tries again.
     */
    @Transactional(noRollbackFor = NoAvailableAgentException.class)
    public Assignment assign(TicketRequest request) {
        Client client = clients.getForUpdate(request.clientId())
                .orElseThrow(() -> NotFoundException.of("Client", request.clientId()));

        Optional<Assignment> existing = assignments.findAssigned(request.ticketId());
        if (existing.isPresent()) {
            return sameTicket(existing.get().clientId(), request, existing.get());
        }
        Optional<Ticket> waiting = tickets.get(request.ticketId());
        waiting.ifPresent(ticket -> sameTicket(ticket.clientId(), request, null));

        if (!client.active()) {
            throw new InvalidRequestException(client.name() + " is deactivated and takes no new tickets");
        }

        TicketType ticketType = activeTicketType(request.ticketType());
        Candidates candidates = candidates(client, ticketType.code(), null);
        if (candidates.eligible().isEmpty()) {
            String why = noAgentReason(candidates);
            assignments.add(record(client, request, ticketType, null, why));
            if (waiting.isEmpty()) {
                tickets.add(Ticket.queued(request.ticketId(), client.id(), ticketType.code(), request.about(),
                        Instant.now(clock)));
                notifications.ticketWaiting(client, request.ticketId(), ticketType.code(), why);
            }
            throw noAgent(client, request.ticketId(), candidates.skipped());
        }

        Pick pick = strategies.get(client.strategy())
                .pick(client, candidates.eligible(), new TodaysHistory(assignments, away));
        String reason = reason(pick.reason(), candidates, ticketType.code());
        Assignment assignment = assignments.add(record(client, request, ticketType, pick.member(), reason));
        if (waiting.isPresent()) {
            tickets.update(waiting.get().ownedBy(assignment.agentId(), assignment.createdAt()));
        } else {
            tickets.add(Ticket.assigned(assignment, request.about()));
        }
        return assignment;
    }

    /**
     * Moves a not-started ticket off its owner with the client's method, or to the Queue if nobody can
     * take it. Does nothing if the ticket has been started or moved meanwhile. Returns the new owner's record.
     */
    @Transactional
    public Optional<Assignment> moveNotStarted(String ticketId, String ownerId, String why) {
        Ticket ticket = requireTicket(ticketId);
        Client client = lock(ticket.clientId());
        ticket = requireTicket(ticketId);
        if (!ownerId.equals(ticket.agentId()) || ticket.status() != TicketStatus.ASSIGNED) {
            return Optional.empty();
        }
        return moveByStrategy(client, ticket, why);
    }

    /** Re-assigns an open ticket with the client's method, never back to its owner. Empty: it went to the queue. */
    @Transactional
    public Optional<Assignment> reassign(String ticketId, String ownerId, String why) {
        Ticket ticket = requireTicket(ticketId);
        Client client = lock(ticket.clientId());
        ticket = stillWith(requireTicket(ticketId), ownerId);
        return moveByStrategy(client, ticket, why);
    }

    /**
     * A person picks the new owner. They may pick anyone active and not on leave, even outside the client; the
     * reason says so. {@code ownerId} is who the caller saw holding it (null: waiting in the queue). If that has
     * changed meanwhile, someone else got there first, and nothing happens.
     */
    @Transactional
    public Assignment assignByHand(String ticketId, String ownerId, String agentId, String why) {
        Ticket ticket = requireTicket(ticketId);
        Client client = lock(ticket.clientId());
        ticket = stillWith(requireTicket(ticketId), ownerId);
        Agent agent = agents.get(agentId)
                .filter(Agent::active)
                .orElseThrow(() -> new InvalidRequestException("Pick an active agent"));
        if (agentId.equals(ticket.agentId())) {
            throw new InvalidRequestException(agent.name() + " already has " + ticketId);
        }
        Optional<Leave> leave = away.of(agentId);
        if (leave.isPresent()) {
            throw new InvalidRequestException(agent.name() + " is on leave " + leave.get().label());
        }

        List<String> parts = new ArrayList<>(List.of(why));
        if (clients.findMember(client.id(), agentId).filter(Member::active).isEmpty()) {
            parts.add(agent.name() + " doesn't work for " + client.name());
        }
        if (!agent.handles(ticket.ticketType())) {
            parts.add(agent.name() + " doesn't usually handle " + ticket.ticketType());
        }
        Member member = new Member(client.id(), agent, 0);
        return moveTo(client, ticket, member, String.join("; ", parts));
    }

    /** Who would get a new ticket of this type right now. Nothing is assigned or logged. */
    @Transactional(readOnly = true)
    public Preview preview(String clientId, String ticketTypeCode) {
        Client client = clients.get(clientId).orElseThrow(() -> NotFoundException.of("Client", clientId));
        if (!client.active()) {
            throw new InvalidRequestException(client.name() + " is deactivated and takes no new tickets");
        }
        TicketType ticketType = activeTicketType(ticketTypeCode);
        Candidates candidates = candidates(client, ticketType.code(), null);
        if (candidates.eligible().isEmpty()) {
            return new Preview(ticketType, null, noAgentReason(candidates));
        }
        Pick pick = strategies.get(client.strategy())
                .pick(client, candidates.eligible(), new TodaysHistory(assignments, away));
        return new Preview(ticketType, pick.member().agent().name(),
                reason(pick.reason(), candidates, ticketType.code()));
    }

    /** {@code agentName} is null when the ticket would wait in the Queue. */
    public record Preview(TicketType ticketType, String agentName, String reason) {}

    @Transactional(readOnly = true)
    public List<Assignment> list(String clientId, String agentId, LocalDate day) {
        TimeWindow window = day == null ? null : TimeWindow.ofDay(day, clock.getZone());
        return assignments.search(clientId, agentId, window);
    }

    private Optional<Assignment> moveByStrategy(Client client, Ticket ticket, String why) {
        Candidates candidates = candidates(client, ticket.ticketType(), ticket.agentId());
        if (candidates.eligible().isEmpty()) {
            String reason = why + "; " + noAgentReason(candidates);
            assignments.markMoved(ticket.id());
            assignments.add(record(client, request(ticket), ticketType(ticket), null, reason));
            tickets.update(ticket.toQueue(Instant.now(clock)));
            events.publishEvent(new OwnerChange(ticket.id(), client.id(), null, reason, Instant.now(clock)));
            notifications.ticketWaiting(client, ticket.id(), ticket.ticketType(), reason);
            return Optional.empty();
        }
        Pick pick = strategies.get(client.strategy())
                .pick(client, candidates.eligible(), new TodaysHistory(assignments, away));
        return Optional.of(moveTo(client, ticket, pick.member(),
                why + "; " + reason(pick.reason(), candidates, ticket.ticketType())));
    }

    private Assignment moveTo(Client client, Ticket ticket, Member member, String reason) {
        assignments.markMoved(ticket.id());
        Assignment assignment = assignments.add(record(client, request(ticket), ticketType(ticket), member, reason));
        tickets.update(ticket.ownedBy(member.agent().id(), assignment.createdAt()));
        events.publishEvent(new OwnerChange(
                ticket.id(), client.id(), member.agent().id(), reason, assignment.createdAt()));
        return assignment;
    }

    /** {@code leaving} (may be null) is never picked: it's the agent the ticket is moving away from. */
    private Candidates candidates(Client client, String ticketType, String leaving) {
        List<Member> members = clients.members(client.id()).stream()
                .filter(member -> !member.agent().id().equals(leaving))
                .toList();
        LocalDate today = LocalDate.now(clock);
        List<Leave> onLeave = away.of(members.stream().map(m -> m.agent().id()).toList());
        return Availability.find(members, onLeave, today, ticketType);
    }

    private Client lock(String clientId) {
        return clients.getForUpdate(clientId).orElseThrow(() -> NotFoundException.of("Client", clientId));
    }

    private Ticket requireTicket(String ticketId) {
        return tickets.get(ticketId).orElseThrow(() -> NotFoundException.of("Ticket", ticketId));
    }

    private Ticket stillWith(Ticket ticket, String ownerId) {
        if (!ticket.status().isOpen()) {
            throw new InvalidRequestException(
                    ticket.id() + " is already " + ticket.status().label().toLowerCase(Locale.ROOT));
        }
        if (!Objects.equals(ticket.agentId(), ownerId)) {
            String now = ticket.agentId() == null
                    ? "it's waiting in the Queue"
                    : "it's with " + agents.get(ticket.agentId()).map(Agent::name).orElse(ticket.agentId());
            throw new InvalidRequestException("Someone else already moved " + ticket.id() + ": " + now);
        }
        return ticket;
    }

    private TicketType ticketType(Ticket ticket) {
        return ticketTypes.get(ticket.ticketType())
                .orElseGet(() -> new TicketType(ticket.ticketType(), ticket.ticketType(), 1));
    }

    private static TicketRequest request(Ticket ticket) {
        return new TicketRequest(ticket.clientId(), ticket.id(), ticket.ticketType());
    }

    private TicketType activeTicketType(String code) {
        return ticketTypes.get(code)
                .filter(TicketType::active)
                .orElseThrow(() -> new InvalidRequestException(
                        "Unknown ticket type '" + code + "'",
                        Map.of("known_ticket_types", ticketTypes.listAll().stream()
                                .filter(TicketType::active)
                                .map(TicketType::code)
                                .toList())));
    }

    private Assignment record(
            Client client, TicketRequest request, TicketType ticketType, Member member, String reason) {
        return new Assignment(
                null,
                request.ticketId(),
                client.id(),
                ticketType.code(),
                ticketType.weight(),
                member == null ? null : member.agent().id(),
                member == null ? null : member.agent().name(),
                client.strategy(),
                member == null ? AssignmentStatus.NO_AGENT : AssignmentStatus.ASSIGNED,
                reason,
                Instant.now(clock));
    }

    private static Assignment sameTicket(String existingClientId, TicketRequest request, Assignment existing) {
        if (!existingClientId.equals(request.clientId())) {
            throw new AlreadyExistsException("Ticket '" + request.ticketId()
                    + "' is already assigned for client '" + existingClientId + "'");
        }
        return existing;
    }

    private static String reason(String base, Candidates candidates, String ticketType) {
        List<String> parts = new ArrayList<>(List.of(base));
        if (candidates.specialists()) {
            parts.set(0, base.replaceFirst(": ", ": specialist in " + ticketType + "; "));
        }
        if (candidates.fallback()) {
            parts.add("nobody available handles " + ticketType
                    + ", so all available agents were considered");
        }
        if (!candidates.skipped().isEmpty()) {
            parts.add("skipped " + Availability.describe(candidates.skipped()));
        }
        return String.join("; ", parts);
    }

    private static String noAgentReason(Candidates candidates) {
        if (candidates.skipped().isEmpty()) {
            return "no available agent: this client has no agents";
        }
        return "no available agent: " + Availability.describe(candidates.skipped());
    }

    private static NoAvailableAgentException noAgent(Client client, String ticketId, List<Skip> skipped) {
        List<Map<String, String>> who = skipped.stream()
                .map(skip -> Map.of(
                        "agent_id", skip.agent().id(),
                        "agent_name", skip.agent().name(),
                        "why", skip.why()))
                .toList();
        return new NoAvailableAgentException(
                "No agent is available for " + client.name() + " right now. The ticket waits in the Queue",
                Map.of("client_id", client.id(), "ticket_id", ticketId, "skipped", who));
    }
}
