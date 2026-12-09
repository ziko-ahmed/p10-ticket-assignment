package io.prosperr.assignment.domain;

import java.time.Instant;

/** An in-app message to one person. */
public record Notification(
        Long id,
        long userId,
        NotificationKind kind,
        String ticketId,
        String message,
        Instant createdAt,
        boolean read) {}
