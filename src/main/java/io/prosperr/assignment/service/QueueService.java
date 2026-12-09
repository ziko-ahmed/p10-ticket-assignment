package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.HandoverRequest;
import io.prosperr.assignment.domain.HandoverStatus;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.ClientRepository;
import io.prosperr.assignment.domain.port.HandoverRepository;
import io.prosperr.assignment.domain.port.TicketRepository;
import io.prosperr.assignment.service.QueueView.AgentLoad;
import io.prosperr.assignment.service.QueueView.Choice;
import io.prosperr.assignment.service.QueueView.Handover;
import io.prosperr.assignment.service.QueueView.OpenTicket;
import io.prosperr.assignment.service.QueueView.Waiting;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Supervisors step in where the rules can't decide: they assign waiting tickets by hand, decide hand-over requests, and
 * re-assign directly when an agent can't ask (sudden sick leave).
 */
@Service
@Transactional
public class QueueService {

    private static final int MAX_REASON = 500;

    private final AssignmentService assignments;
    private final TicketRepository tickets;
    private final HandoverRepository handovers;
    private final AgentRepository agents;
    private final ClientRepository clients;
    private final AwayNow away;
    private final NotificationService notifications;
    private final EscalationService escalations;
    private final Clock clock;

    public QueueService(
            AssignmentService assignments,
            TicketRepository tickets,
            HandoverRepository handovers,
            AgentRepository agents,
            ClientRepository clients,
            AwayNow away,
            NotificationService notifications,
            EscalationService escalations,
            Clock clock) {
        this.assignments = assignments;
        this.tickets = tickets;
        this.handovers = handovers;
        this.agents = agents;
        this.clients = clients;
        this.away = away;
        this.notifications = notifications;
        this.escalations = escalations;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public QueueView view(UserAccount me) {
        Map<String, Agent> agentsById = agents.listAll().stream()
                .collect(Collectors.toMap(Agent::id, Function.identity()));
        Map<String, String> clientNames = clients.listAll().stream()
                .collect(Collectors.toMap(Client::id, Client::name));
        Map<String, Leave> onLeave = away.of(agentsById.keySet()).stream()
                .collect(Collectors.toMap(Leave::agentId, Function.identity(), (first, second) -> first));

        List<Waiting> waiting = tickets.inQueue().stream()
                .map(ticket -> new Waiting(
                        ticket,
                        clientNames.getOrDefault(ticket.clientId(), ticket.clientId()),
                        escalations.overdue(ticket.updatedAt())))
                .toList();
        List<Handover> requests = handovers.pending().stream()
                .map(request -> tickets.get(request.ticketId()).map(ticket -> new Handover(
                        request,
                        ticket,
                        name(agentsById, request.agentId()),
                        clientNames.get(ticket.clientId()),
                        escalations.overdue(request.createdAt()))))
                .flatMap(Optional::stream)
                .toList();

        Map<String, List<OpenTicket>> byOwner = tickets.openFor(agentsById.keySet()).stream()
                .map(ticket -> new OpenTicket(ticket, clientNames.get(ticket.clientId())))
                .collect(Collectors.groupingBy(open -> open.ticket().agentId()));
        List<Agent> byName = agentsById.values().stream()
                .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                .toList();
        List<AgentLoad> workload = byName.stream()
                .filter(agent -> agent.active() || byOwner.containsKey(agent.id()))
                .map(agent -> new AgentLoad(
                        agent,
                        Optional.ofNullable(onLeave.get(agent.id())).map(Leave::label).orElse(null),
                        byOwner.getOrDefault(agent.id(), List.of())))
                .toList();
        List<Choice> available = byName.stream()
                .filter(Agent::active)
                .filter(agent -> !onLeave.containsKey(agent.id()))
                .map(agent -> new Choice(agent, Set.copyOf(clients.clientIdsOf(List.of(agent.id())))))
                .toList();
        return new QueueView(waiting, requests, workload, available, notifications.recent(me.id()));
    }

    /** Takes a ticket out of the Queue. If two people pick at once, the first one wins. */
    public Assignment assignFromQueue(UserAccount me, String ticketId, String agentId) {
        Ticket ticket = requireTicket(ticketId);
        return assignments.assignByHand(ticket.id(), null, agentId, "assigned by hand by " + me.name());
    }

    /** For an agent who can't ask (sudden sick leave). Null agent: the client's method picks. */
    public Optional<Assignment> reassign(UserAccount me, String ticketId, String agentId) {
        Ticket ticket = requireTicket(ticketId);
        if (ticket.agentId() == null) {
            throw new InvalidRequestException(ticketId + " is waiting in the Queue: assign it from there");
        }
        String why = "re-assigned by " + me.name() + ", no request";
        Optional<Assignment> moved = agentId == null
                ? assignments.reassign(ticket.id(), ticket.agentId(), why)
                : Optional.of(assignments.assignByHand(ticket.id(), ticket.agentId(), agentId, why));
        handovers.pendingFor(ticketId).ifPresent(request -> close(request, HandoverStatus.CLOSED, null, me));
        return moved;
    }

    /** An agent asks their supervisor to give a started ticket to someone else. */
    public HandoverRequest requestHandover(String agentId, String ticketId, String reason) {
        Ticket ticket = tickets.get(ticketId)
                .filter(found -> agentId.equals(found.agentId()))
                .orElseThrow(() -> NotFoundException.of("Ticket", ticketId));
        if (!ticket.status().isStarted()) {
            throw new InvalidRequestException(
                    "Only started tickets need a hand-over. Not-started ones move by themselves when you're on leave");
        }
        String why = reason == null ? "" : reason.strip();
        if (why.isEmpty() || why.length() > MAX_REASON) {
            throw new InvalidRequestException("Say why, in up to " + MAX_REASON + " characters");
        }
        if (handovers.pendingFor(ticketId).isPresent()) {
            throw new AlreadyExistsException("You already asked to hand over " + ticketId);
        }
        HandoverRequest request = handovers.add(HandoverRequest.asked(ticketId, agentId, why, Instant.now(clock)));
        notifications.handoverRequested(agentId, name(agentId), ticket, why);
        return request;
    }

    /** Approves a hand-over. Null agent: the client's method picks. Empty: nobody was free, so it went to the Queue. */
    public Optional<Assignment> approve(UserAccount me, long requestId, String agentId) {
        HandoverRequest request = pendingRequest(requestId);
        String why = "handed over: " + name(request.agentId()) + " asked (" + request.reason() + "), approved by "
                + me.name();
        Optional<Assignment> moved = agentId == null
                ? assignments.reassign(request.ticketId(), request.agentId(), why)
                : Optional.of(assignments.assignByHand(request.ticketId(), request.agentId(), agentId, why));
        close(request, HandoverStatus.APPROVED, null, me);
        return moved;
    }

    /** The ticket stays with the agent, who sees the answer. */
    public HandoverRequest decline(UserAccount me, long requestId, String answer) {
        HandoverRequest request = pendingRequest(requestId);
        String why = answer == null || answer.isBlank() ? null : answer.strip();
        return close(request, HandoverStatus.DECLINED, why, me);
    }

    private HandoverRequest close(HandoverRequest request, HandoverStatus outcome, String answer, UserAccount me) {
        HandoverRequest decided = request.decided(outcome, answer, me.id(), Instant.now(clock));
        handovers.update(decided);
        return decided;
    }

    private HandoverRequest pendingRequest(long requestId) {
        HandoverRequest request = handovers.get(requestId)
                .orElseThrow(() -> NotFoundException.of("Hand-over request", requestId));
        if (!request.pending()) {
            throw new InvalidRequestException(
                    "This request was already " + request.status().label().toLowerCase(Locale.ROOT));
        }
        return request;
    }

    private Ticket requireTicket(String ticketId) {
        return tickets.get(ticketId).orElseThrow(() -> NotFoundException.of("Ticket", ticketId));
    }

    private String name(String agentId) {
        return agents.get(agentId).map(Agent::name).orElse(agentId);
    }

    private static String name(Map<String, Agent> agentsById, String agentId) {
        Agent agent = agentsById.get(agentId);
        return agent == null ? agentId : agent.name();
    }
}
