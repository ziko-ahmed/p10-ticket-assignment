package io.prosperr.assignment.domain;

public enum HandoverStatus {
    PENDING,
    APPROVED,
    DECLINED,
    /** The ticket was finished, or moved some other way, before anyone decided. */
    CLOSED;

    public String label() {
        return switch (this) {
            case PENDING -> "Waiting for your supervisor";
            case APPROVED -> "Approved";
            case DECLINED -> "Declined";
            case CLOSED -> "Closed";
        };
    }
}
