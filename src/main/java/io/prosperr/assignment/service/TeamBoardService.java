package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.HandoverRequest;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketStatus;
import io.prosperr.assignment.domain.TimeWindow;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.domain.port.ClientRepository;
import io.prosperr.assignment.domain.port.HandoverRepository;
import io.prosperr.assignment.domain.port.SubtaskRepository.Progress;
import io.prosperr.assignment.domain.port.SubtaskRepository;
import io.prosperr.assignment.domain.port.TicketNoteRepository;
import io.prosperr.assignment.domain.port.TicketRepository;
import io.prosperr.assignment.service.TeamBoard.Card;
import io.prosperr.assignment.service.TeamBoard.Filter;
import io.prosperr.assignment.service.TeamBoard.Lane;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The supervisors' board: every ticket, who has it, and how far along it is. A supervisor starts on the teams they
 * lead; the manager starts on everyone. Nothing here changes a ticket: status stays the agent's to set.
 */
@Service
@Transactional(readOnly = true)
public class TeamBoardService {

    private static final Comparator<Card> ORDER = Comparator
            .comparing((Card card) -> card.ticket().priority())
            .thenComparing(card -> card.ticket().assignedAt());

    private final TicketRepository tickets;
    private final ClientRepository clients;
    private final HandoverRepository handovers;
    private final SubtaskRepository subtasks;
    private final TicketNoteRepository notes;
    private final AgentService agents;
    private final TeamService teams;
    private final EscalationService escalation;
    private final AwayNow away;
    private final Clock clock;

    public TeamBoardService(
            TicketRepository tickets,
            ClientRepository clients,
            HandoverRepository handovers,
            SubtaskRepository subtasks,
            TicketNoteRepository notes,
            AgentService agents,
            TeamService teams,
            EscalationService escalation,
            AwayNow away,
            Clock clock) {
        this.tickets = tickets;
        this.clients = clients;
        this.handovers = handovers;
        this.subtasks = subtasks;
        this.notes = notes;
        this.agents = agents;
        this.teams = teams;
        this.escalation = escalation;
        this.away = away;
        this.clock = clock;
    }

    /** {@code team} null means "the default": the teams a supervisor leads, or everyone for the manager. */
    public TeamBoard view(UserAccount me, String team, String agentId, String clientId) {
        List<Team> allTeams = teams.listAll();
        boolean leads = allTeams.stream().anyMatch(t -> t.leadIds().contains(me.id()));
        String pickedTeam = team == null ? (me.isSupervisor() && leads ? Filter.MINE : Filter.ALL) : team;
        Filter filter = new Filter(pickedTeam, blank(agentId), blank(clientId));

        List<Client> allClients = clients.listAll();
        Map<String, String> clientNames = allClients.stream().collect(Collectors.toMap(Client::id, Client::name));
        Map<String, Agent> agentsById = agents.listAll().stream()
                .collect(Collectors.toMap(Agent::id, Function.identity()));

        List<Ticket> current = tickets.current(TimeWindow.ofDay(LocalDate.now(clock), clock.getZone()).start());
        List<String> ids = current.stream().map(Ticket::id).toList();
        Map<String, Progress> progress = subtasks.progress(ids);
        Map<String, Long> noteCounts = notes.counts(ids);
        Set<String> asked = handovers.latestFor(ids).stream()
                .filter(HandoverRequest::pending)
                .map(HandoverRequest::ticketId)
                .collect(Collectors.toSet());

        Set<String> awayNow = away.of(agentsById.keySet()).stream().map(Leave::agentId).collect(Collectors.toSet());
        Predicate<Ticket> shown = shown(filter, me, allTeams);
        List<Card> cards = current.stream()
                .filter(shown)
                .map(ticket -> {
                    Agent agent = ticket.agentId() == null ? null : agentsById.get(ticket.agentId());
                    String teamNames = agent == null ? "" : allTeams.stream().filter(t -> t.has(agent.id()))
                            .map(Team::name).collect(Collectors.joining(", "));
                    return new Card(
                            ticket,
                            clientNames.getOrDefault(ticket.clientId(), ticket.clientId()),
                            agent,
                            teamNames.isEmpty() ? null : teamNames,
                            progress.getOrDefault(ticket.id(), new Progress(0, 0)),
                            noteCounts.getOrDefault(ticket.id(), 0L),
                            asked.contains(ticket.id()),
                            ticket.status() == TicketStatus.IN_QUEUE && escalation.overdue(ticket.updatedAt()),
                            agent != null && awayNow.contains(agent.id()));
                })
                .sorted(ORDER)
                .toList();

        List<Lane> lanes = List.of(
                lane("QUEUE", "Waiting in the Queue", cards, Set.of(TicketStatus.IN_QUEUE)),
                lane(TicketStatus.ASSIGNED.name(), "Not started", cards, Set.of(TicketStatus.ASSIGNED)),
                lane(TicketStatus.IN_PROGRESS.name(), "In progress", cards, Set.of(TicketStatus.IN_PROGRESS)),
                lane(TicketStatus.WAITING_ON_CUSTOMER.name(), "Waiting on customer", cards,
                        Set.of(TicketStatus.WAITING_ON_CUSTOMER)),
                lane(TicketStatus.RESOLVED.name(), "Resolved today", cards,
                        Set.of(TicketStatus.RESOLVED, TicketStatus.CLOSED)));
        return new TeamBoard(lanes, filter, allTeams, leads,
                agentsById.values().stream().sorted(Comparator.comparing(Agent::name)).toList(), allClients);
    }

    /**
     * Which tickets the filter keeps. A ticket in the Queue has no agent yet: it shows for a team when one of that
     * team's agents works for its client, and never when one agent is picked.
     */
    private Predicate<Ticket> shown(Filter filter, UserAccount me, List<Team> allTeams) {
        Predicate<String> inTeam = switch (filter.team()) {
            case Filter.ALL -> agentId -> true;
            case Filter.NO_TEAM -> agentId -> allTeams.stream().noneMatch(t -> t.has(agentId));
            case Filter.MINE -> agentId -> allTeams.stream()
                    .anyMatch(t -> t.leadIds().contains(me.id()) && t.has(agentId));
            default -> agentId -> allTeams.stream()
                    .anyMatch(t -> String.valueOf(t.id()).equals(filter.team()) && t.has(agentId));
        };
        return ticket -> {
            if (filter.client() != null && !filter.client().equals(ticket.clientId())) {
                return false;
            }
            if (ticket.agentId() == null) {
                return filter.agent() == null && (Filter.ALL.equals(filter.team())
                        || clients.members(ticket.clientId()).stream()
                                .map(Member::agent).map(Agent::id).anyMatch(inTeam));
            }
            return (filter.agent() == null || filter.agent().equals(ticket.agentId()))
                    && inTeam.test(ticket.agentId());
        };
    }

    private static Lane lane(String key, String title, List<Card> cards, Set<TicketStatus> statuses) {
        return new Lane(key, title, cards.stream().filter(card -> statuses.contains(card.ticket().status())).toList());
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
