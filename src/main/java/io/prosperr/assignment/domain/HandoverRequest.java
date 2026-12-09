package io.prosperr.assignment.domain;

import java.time.Instant;

/** An agent asking ops to give a started ticket to someone else. Agents ask; only ops re-assign. */
public record HandoverRequest(
        Long id,
        String ticketId,
        String agentId,
        String reason,
        HandoverStatus status,
        String answer,
        Long decidedBy,
        Instant createdAt,
        Instant decidedAt) {

    public static HandoverRequest asked(String ticketId, String agentId, String reason, Instant at) {
        return new HandoverRequest(null, ticketId, agentId, reason, HandoverStatus.PENDING, null, null, at, null);
    }

    public HandoverRequest decided(HandoverStatus outcome, String newAnswer, Long by, Instant at) {
        return new HandoverRequest(id, ticketId, agentId, reason, outcome, newAnswer, by, createdAt, at);
    }

    public boolean pending() {
        return status == HandoverStatus.PENDING;
    }
}
