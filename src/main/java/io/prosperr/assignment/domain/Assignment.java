package io.prosperr.assignment.domain;

import java.time.Instant;

public record Assignment(
        Long id,
        String ticketId,
        String clientId,
        String ticketType,
        int weight,
        String agentId,
        String agentName,
        StrategyName strategy,
        AssignmentStatus status,
        String reason,
        Instant createdAt) {

    public Assignment withId(long newId) {
        return new Assignment(
                newId, ticketId, clientId, ticketType, weight, agentId, agentName,
                strategy, status, reason, createdAt);
    }
}
