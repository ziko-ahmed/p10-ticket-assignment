package io.prosperr.assignment.domain;

public enum AssignmentStatus {
    ASSIGNED,
    NO_AGENT,
    /** Was the owner, until the ticket moved to someone else or to the supervisor queue. */
    MOVED
}
