package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.ClientRepository;
import io.prosperr.assignment.domain.port.TeamRepository;
import io.prosperr.assignment.domain.port.TicketTypeRepository;
import io.prosperr.assignment.domain.port.UserRepository;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Teams: any number of agents, leads (supervisors) and managers, covering some ticket types and clients (or all).
 * Teams decide who hears about what and what people see. Who gets a ticket is decided by clients and skills.
 */
@Service
@Transactional
public class TeamService {

    private final TeamRepository teams;
    private final AgentRepository agents;
    private final UserRepository users;
    private final TicketTypeRepository ticketTypes;
    private final ClientRepository clients;

    public TeamService(
            TeamRepository teams,
            AgentRepository agents,
            UserRepository users,
            TicketTypeRepository ticketTypes,
            ClientRepository clients) {
        this.teams = teams;
        this.agents = agents;
        this.users = users;
        this.ticketTypes = ticketTypes;
        this.clients = clients;
    }

    @Transactional(readOnly = true)
    public List<Team> listAll() {
        return teams.listAll();
    }

    @Transactional(readOnly = true)
    public Team get(long teamId) {
        return teams.get(teamId).orElseThrow(() -> NotFoundException.of("Team", teamId));
    }

    @Transactional(readOnly = true)
    public List<Team> of(String agentId) {
        return teams.listAll().stream().filter(team -> team.has(agentId)).toList();
    }

    @Transactional(readOnly = true)
    public List<Team> ledBy(long userId) {
        return teams.listAll().stream().filter(team -> team.leadIds().contains(userId)).toList();
    }

    public Team create(String name) {
        return teams.add(new Team(0, freeName(name, null), Set.of(), Set.of(), Set.of(), Set.of(), Set.of()));
    }

    /** Null sets leave that part as it is. */
    public Team update(long teamId, String name, Set<String> agentIds, Set<Long> leadIds, Set<Long> managerIds,
            Set<String> types, Set<String> clientIds) {
        Team team = get(teamId);
        Team updated = new Team(
                teamId,
                name == null ? team.name() : freeName(name, teamId),
                agentIds == null ? team.agentIds() : check(agentIds, id -> agents.get(id).isPresent(), "agent"),
                leadIds == null ? team.leadIds() : people(leadIds, UserAccount::isSupervisor, "supervisor"),
                managerIds == null ? team.managerIds() : people(managerIds, UserAccount::isAdmin, "manager"),
                types == null ? team.ticketTypes() : check(types, code -> ticketTypes.get(code).isPresent(),
                        "ticket type"),
                clientIds == null ? team.clientIds() : check(clientIds, id -> clients.get(id).isPresent(), "client"));
        teams.update(updated);
        return updated;
    }

    public Team delete(long teamId) {
        Team team = get(teamId);
        teams.delete(teamId);
        return team;
    }

    /** Puts the agent in exactly these teams. */
    public void setTeamsOf(String agentId, Collection<Long> teamIds) {
        agents.get(agentId).orElseThrow(() -> NotFoundException.of("Agent", agentId));
        Set<Long> wanted = Set.copyOf(teamIds);
        for (Team team : teams.listAll()) {
            boolean in = wanted.contains(team.id());
            if (in != team.has(agentId)) {
                Set<String> members = new HashSet<>(team.agentIds());
                if (in) {
                    members.add(agentId);
                } else {
                    members.remove(agentId);
                }
                teams.update(team.withPeople(members, team.leadIds(), team.managerIds()));
            }
        }
        wanted.forEach(this::get);
    }

    public void addAgent(long teamId, String agentId) {
        Team team = get(teamId);
        Set<String> members = new HashSet<>(team.agentIds());
        members.add(agentId);
        update(teamId, null, members, null, null, null, null);
    }

    public void removeAgent(long teamId, String agentId) {
        Team team = get(teamId);
        Set<String> members = new HashSet<>(team.agentIds());
        members.remove(agentId);
        teams.update(team.withPeople(members, team.leadIds(), team.managerIds()));
    }

    private String freeName(String name, Long teamId) {
        if (name == null || name.isBlank()) {
            throw new InvalidRequestException("A team needs a name");
        }
        String clean = name.strip();
        teams.named(clean)
                .filter(other -> !Objects.equals(other.id(), teamId))
                .ifPresent(other -> {
                    throw new AlreadyExistsException("There's already a team called " + other.name());
                });
        return clean;
    }

    private Set<Long> people(Set<Long> ids, Predicate<UserAccount> role, String what) {
        for (Long id : ids) {
            users.get(id).filter(UserAccount::active).filter(role)
                    .orElseThrow(() -> new InvalidRequestException("Pick an active " + what));
        }
        return Set.copyOf(ids);
    }

    private static Set<String> check(Set<String> ids, Predicate<String> exists, String what) {
        for (String id : ids) {
            if (!exists.test(id)) {
                throw new InvalidRequestException("Unknown " + what + " '" + id + "'");
            }
        }
        return Set.copyOf(ids);
    }
}
