package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.HandoverRequest;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketStatus;
import io.prosperr.assignment.domain.port.SubtaskRepository.Progress;
import java.util.Comparator;
import java.util.List;

/** An agent's own work: open tickets first, then what they finished today. */
public record AgentDesk(List<Item> open, List<Item> doneToday) {

    /** Most urgent first, then the oldest. */
    private static final Comparator<Item> ORDER = Comparator
            .comparing((Item item) -> item.ticket().priority())
            .thenComparing(item -> item.ticket().assignedAt());

    /**
     * A ticket with what the agent needs to see next to it. {@code handover} is the latest request, or null;
     * {@code progress} is the checklist so far (0 of 0 when there is none); {@code notes} how many notes it has.
     */
    public record Item(Ticket ticket, String clientName, String reason, HandoverRequest handover, Progress progress,
            long notes) {

        public Item(Ticket ticket, String clientName, String reason, HandoverRequest handover) {
            this(ticket, clientName, reason, handover, new Progress(0, 0), 0);
        }

        /** Started, and not already asked about: the agent may ask for a hand-over. */
        public boolean canAskHandover() {
            return ticket.status().isStarted() && (handover == null || !handover.pending());
        }

        /** A hand-over is waiting for the supervisor. */
        public boolean handoverPending() {
            return handover != null && handover.pending();
        }

        /** For drag and drop: the columns this card may move to. */
        public String moves() {
            return String.join(" ", ticket.status().next().stream().map(TicketStatus::name).toList());
        }
    }

    /** One column of the board. {@code status} is where a card dropped here goes. */
    public record Column(TicketStatus status, String title, List<Item> items) {}

    /** Not started, In progress, Waiting on customer, Resolved today (closed ones too). */
    public List<Column> board() {
        return List.of(
                column(TicketStatus.ASSIGNED, "Not started", open),
                column(TicketStatus.IN_PROGRESS, "In progress", open),
                column(TicketStatus.WAITING_ON_CUSTOMER, "Waiting on customer", open),
                new Column(TicketStatus.RESOLVED, "Resolved today", doneToday.stream().sorted(ORDER).toList()));
    }

    private static Column column(TicketStatus status, String title, List<Item> from) {
        return new Column(status, title, from.stream()
                .filter(item -> item.ticket().status() == status)
                .sorted(ORDER)
                .toList());
    }
}
