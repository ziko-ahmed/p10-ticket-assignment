package io.prosperr.assignment.domain;

import java.util.List;

/**
 * Where a ticket is. The agent who owns it moves it along; the main app can too. A ticket nobody could take
 * waits in the Queue, and only an assignment (by ops, or a retry that finds someone) moves it on.
 */
public enum TicketStatus {
    ASSIGNED,
    IN_PROGRESS,
    WAITING_ON_CUSTOMER,
    RESOLVED,
    CLOSED,
    IN_QUEUE;

    /** The statuses a ticket may move to from this one. */
    public List<TicketStatus> next() {
        return switch (this) {
            case ASSIGNED -> List.of(IN_PROGRESS);
            case IN_PROGRESS -> List.of(WAITING_ON_CUSTOMER, RESOLVED);
            case WAITING_ON_CUSTOMER -> List.of(IN_PROGRESS, RESOLVED);
            case RESOLVED -> List.of(CLOSED, IN_PROGRESS);
            case CLOSED, IN_QUEUE -> List.of();
        };
    }

    public boolean isOpen() {
        return this != RESOLVED && this != CLOSED;
    }

    /** Started tickets stay with their agent; only ops can hand them over (PRODUCT.md §4). */
    public boolean isStarted() {
        return this == IN_PROGRESS || this == WAITING_ON_CUSTOMER;
    }

    public String label() {
        return switch (this) {
            case ASSIGNED -> "Not started";
            case IN_PROGRESS -> "In progress";
            case WAITING_ON_CUSTOMER -> "Waiting on customer";
            case RESOLVED -> "Resolved";
            case CLOSED -> "Closed";
            case IN_QUEUE -> "In the Queue";
        };
    }

    /** What the button that moves a ticket into this status says. */
    public String action() {
        return switch (this) {
            case ASSIGNED -> "Not started";
            case IN_PROGRESS -> "Work on it";
            case WAITING_ON_CUSTOMER -> "Waiting on customer";
            case RESOLVED -> "Resolve";
            case CLOSED -> "Close";
            case IN_QUEUE -> "Send to the Queue";
        };
    }
}
