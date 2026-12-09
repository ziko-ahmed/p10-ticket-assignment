package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.HandoverRequest;
import io.prosperr.assignment.domain.HandoverStatus;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.Priority;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketStatus;
import io.prosperr.assignment.domain.TimeWindow;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.domain.port.AssignmentRepository;
import io.prosperr.assignment.domain.port.ClientRepository;
import io.prosperr.assignment.domain.port.HandoverRepository;
import io.prosperr.assignment.domain.port.SubtaskRepository;
import io.prosperr.assignment.domain.port.SubtaskRepository.Progress;
import io.prosperr.assignment.domain.port.TicketNoteRepository;
import io.prosperr.assignment.domain.port.TicketRepository;
import io.prosperr.assignment.service.AgentDesk.Item;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TicketService {

    private final TicketRepository tickets;
    private final AssignmentRepository assignments;
    private final ClientRepository clients;
    private final HandoverRepository handovers;
    private final SubtaskRepository subtasks;
    private final TicketNoteRepository notes;
    private final Clock clock;

    public TicketService(
            TicketRepository tickets,
            AssignmentRepository assignments,
            ClientRepository clients,
            HandoverRepository handovers,
            SubtaskRepository subtasks,
            TicketNoteRepository notes,
            Clock clock) {
        this.tickets = tickets;
        this.assignments = assignments;
        this.clients = clients;
        this.handovers = handovers;
        this.subtasks = subtasks;
        this.notes = notes;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Ticket get(String ticketId) {
        return tickets.get(ticketId).orElseThrow(() -> NotFoundException.of("Ticket", ticketId));
    }

    /** The main app reporting a status change. */
    public Ticket changeStatus(String ticketId, TicketStatus next) {
        return save(get(ticketId).moveTo(next, Instant.now(clock)));
    }

    /** The main app changing a ticket's priority. */
    public Ticket changePriority(String ticketId, Priority priority) {
        return save(get(ticketId).withPriority(priority, Instant.now(clock)));
    }

    /** A person changing it: the ticket's own agent, or a supervisor or the manager. */
    public Ticket changePriority(UserAccount by, String ticketId, Priority priority) {
        return save(visibleTo(by, ticketId).withPriority(priority, Instant.now(clock)));
    }

    /** A ticket this person may open: an agent only their own (anything else is not found), staff any. */
    @Transactional(readOnly = true)
    public Ticket visibleTo(UserAccount by, String ticketId) {
        Ticket ticket = get(ticketId);
        if (by.isAgent() && !Objects.equals(by.agentId(), ticket.agentId())) {
            throw NotFoundException.of("Ticket", ticketId);
        }
        return ticket;
    }

    /** An agent moving one of their own tickets along. Someone else's ticket is treated as not found. */
    public Ticket changeOwnStatus(String agentId, String ticketId, TicketStatus next) {
        Ticket ticket = tickets.get(ticketId)
                .filter(found -> agentId.equals(found.agentId()))
                .orElseThrow(() -> NotFoundException.of("Ticket", ticketId));
        return save(ticket.moveTo(next, Instant.now(clock)));
    }

    @Transactional(readOnly = true)
    public AgentDesk desk(String agentId) {
        Instant startOfToday = TimeWindow.ofDay(LocalDate.now(clock), clock.getZone()).start();
        Map<String, String> clientNames = clients.listAll().stream()
                .collect(Collectors.toMap(Client::id, Client::name));
        List<Ticket> mine = tickets.forAgent(agentId, startOfToday);
        List<String> ids = mine.stream().map(Ticket::id).toList();
        Map<String, HandoverRequest> requests = handovers.latestFor(ids).stream()
                .collect(Collectors.toMap(HandoverRequest::ticketId, Function.identity()));
        Map<String, Progress> progress = subtasks.progress(ids);
        Map<String, Long> noteCounts = notes.counts(ids);
        List<Item> items = mine.stream()
                .map(ticket -> new Item(
                        ticket,
                        clientNames.getOrDefault(ticket.clientId(), ticket.clientId()),
                        assignments.findAssigned(ticket.id()).map(Assignment::reason).orElse(""),
                        requests.get(ticket.id()),
                        progress.getOrDefault(ticket.id(), new Progress(0, 0)),
                        noteCounts.getOrDefault(ticket.id(), 0L)))
                .toList();
        return new AgentDesk(
                items.stream().filter(item -> item.ticket().status().isOpen()).toList(),
                items.stream().filter(item -> !item.ticket().status().isOpen()).toList());
    }

    /** For screens that show tickets by ID: each ticket that exists, by its ID. */
    @Transactional(readOnly = true)
    public Map<String, Ticket> find(Collection<String> ticketIds) {
        return ticketIds.stream()
                .distinct()
                .map(tickets::get)
                .flatMap(Optional::stream)
                .collect(Collectors.toMap(Ticket::id, Function.identity()));
    }

    /** How many tickets there are, for numbering new ones on the Try it page. */
    @Transactional(readOnly = true)
    public long count() {
        return tickets.count();
    }

    @Transactional(readOnly = true)
    public Map<String, TicketStatus> statuses(Collection<String> ticketIds) {
        return tickets.statuses(ticketIds);
    }

    /** A finished ticket needs no hand-over: a pending request for it closes itself. */
    private Ticket save(Ticket ticket) {
        tickets.update(ticket);
        if (!ticket.status().isOpen()) {
            handovers.pendingFor(ticket.id()).ifPresent(request -> handovers.update(
                    request.decided(HandoverStatus.CLOSED, "The ticket was finished", null, ticket.updatedAt())));
        }
        return ticket;
    }
}
