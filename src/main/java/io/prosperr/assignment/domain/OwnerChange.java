package io.prosperr.assignment.domain;

import java.time.Instant;

/**
 * A ticket changed hands after the main app was first told its owner. {@code agentId} is null when it went back to
 * the Queue.
 */
public record OwnerChange(String ticketId, String clientId, String agentId, String reason, Instant at) {}
