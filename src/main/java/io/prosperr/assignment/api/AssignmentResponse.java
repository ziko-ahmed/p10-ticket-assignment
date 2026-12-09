package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.Assignment;
import java.time.Instant;

public record AssignmentResponse(
        String ticketId,
        String clientId,
        String ticketType,
        String agentId,
        String agentName,
        String strategy,
        String status,
        String reason,
        Instant assignedAt) {

    static AssignmentResponse from(Assignment assignment) {
        return new AssignmentResponse(
                assignment.ticketId(),
                assignment.clientId(),
                assignment.ticketType(),
                assignment.agentId(),
                assignment.agentName(),
                WireNames.of(assignment.strategy()),
                WireNames.of(assignment.status()),
                assignment.reason(),
                assignment.createdAt());
    }
}
