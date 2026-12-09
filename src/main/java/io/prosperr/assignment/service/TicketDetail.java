package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.HandoverRequest;
import io.prosperr.assignment.domain.Subtask;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketNote;
import java.util.List;

/**
 * One ticket, everything about it: what it's about, who has it and why, its checklist and notes.
 * {@code ownerName} is null while it waits in the Queue; {@code handover} is the latest request, or null.
 * {@code mine}: the person looking is the ticket's agent, so they may change its status and checklist.
 */
public record TicketDetail(
        Ticket ticket,
        String clientName,
        String ownerName,
        String reason,
        HandoverRequest handover,
        List<Subtask> subtasks,
        List<TicketNote> notes,
        boolean mine) {

    public long subtasksDone() {
        return subtasks.stream().filter(Subtask::done).count();
    }

    public boolean canAskHandover() {
        return mine && ticket.status().isStarted() && (handover == null || !handover.pending());
    }
}
