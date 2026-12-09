package io.prosperr.assignment.domain;

public enum NotificationKind {
    /** A ticket nobody could take is waiting in the Queue. */
    NO_AGENT,
    HANDOVER_REQUEST,
    /** Nobody acted in time, so the manager is told. */
    ESCALATED
}
