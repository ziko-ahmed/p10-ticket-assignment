package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.Subtask;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketNote;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.AssignmentRepository;
import io.prosperr.assignment.domain.port.ClientRepository;
import io.prosperr.assignment.domain.port.HandoverRepository;
import io.prosperr.assignment.domain.port.SubtaskRepository;
import io.prosperr.assignment.domain.port.TicketNoteRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Working a ticket: its detail page, the agent's checklist and the notes. The ticket's agent writes the checklist;
 * supervisors and the manager can read it. Notes come from the agent and from supervisors.
 */
@Service
@Transactional
public class TicketWorkService {

    static final int MAX_SUBTASKS = 30;

    private final TicketService tickets;
    private final SubtaskRepository subtasks;
    private final TicketNoteRepository notes;
    private final AssignmentRepository assignments;
    private final HandoverRepository handovers;
    private final ClientRepository clients;
    private final AgentRepository agents;
    private final Clock clock;

    public TicketWorkService(
            TicketService tickets,
            SubtaskRepository subtasks,
            TicketNoteRepository notes,
            AssignmentRepository assignments,
            HandoverRepository handovers,
            ClientRepository clients,
            AgentRepository agents,
            Clock clock) {
        this.tickets = tickets;
        this.subtasks = subtasks;
        this.notes = notes;
        this.assignments = assignments;
        this.handovers = handovers;
        this.clients = clients;
        this.agents = agents;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TicketDetail detail(UserAccount by, String ticketId) {
        Ticket ticket = tickets.visibleTo(by, ticketId);
        return new TicketDetail(
                ticket,
                clients.get(ticket.clientId()).map(Client::name).orElse(ticket.clientId()),
                ticket.agentId() == null
                        ? null
                        : agents.get(ticket.agentId()).map(Agent::name).orElse(ticket.agentId()),
                assignments.findAssigned(ticketId).map(Assignment::reason).orElse(""),
                handovers.latestFor(List.of(ticketId)).stream().findFirst().orElse(null),
                subtasks.forTicket(ticketId),
                notes.forTicket(ticketId),
                isOwner(by, ticket));
    }

    public Subtask addSubtask(UserAccount by, String ticketId, String title) {
        Ticket ticket = ownTicket(by, ticketId);
        String text = required(title, "a sub-task", 200);
        if (subtasks.forTicket(ticket.id()).size() >= MAX_SUBTASKS) {
            throw new InvalidRequestException("A ticket can have up to " + MAX_SUBTASKS + " sub-tasks");
        }
        return subtasks.add(ticket.id(), text, Instant.now(clock));
    }

    /** Ticks a sub-task off, or un-ticks it. */
    public Subtask toggleSubtask(UserAccount by, long subtaskId) {
        Subtask subtask = ownSubtask(by, subtaskId);
        subtasks.setDone(subtaskId, !subtask.done());
        return subtasks.get(subtaskId).orElseThrow();
    }

    public void removeSubtask(UserAccount by, long subtaskId) {
        subtasks.remove(ownSubtask(by, subtaskId).id());
    }

    public TicketNote addNote(UserAccount by, String ticketId, String body) {
        Ticket ticket = tickets.visibleTo(by, ticketId);
        String text = required(body, "a note", 2000);
        String role = by.isAgent() ? "Agent" : by.role().label();
        return notes.add(new TicketNote(0, ticket.id(), by.id(), by.name(), role, text, Instant.now(clock)));
    }

    private Ticket ownTicket(UserAccount by, String ticketId) {
        Ticket ticket = tickets.visibleTo(by, ticketId);
        if (!isOwner(by, ticket)) {
            throw new InvalidRequestException("Only " + ticketId + "'s agent changes its sub-tasks");
        }
        if (!ticket.status().isOpen()) {
            throw new InvalidRequestException(ticketId + " is finished, so its sub-tasks can't change");
        }
        return ticket;
    }

    private Subtask ownSubtask(UserAccount by, long subtaskId) {
        Subtask subtask = subtasks.get(subtaskId).orElseThrow(() -> NotFoundException.of("Sub-task", subtaskId));
        ownTicket(by, subtask.ticketId());
        return subtask;
    }

    private static boolean isOwner(UserAccount by, Ticket ticket) {
        return by.isAgent() && Objects.equals(by.agentId(), ticket.agentId());
    }

    private static String required(String text, String what, int max) {
        String trimmed = text == null ? "" : text.strip();
        if (trimmed.isEmpty()) {
            throw new InvalidRequestException("Write " + what + " first");
        }
        if (trimmed.length() > max) {
            throw new InvalidRequestException("Keep " + what + " under " + max + " characters");
        }
        return trimmed;
    }
}
