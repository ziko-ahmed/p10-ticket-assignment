package io.prosperr.assignment.domain;

import java.time.Instant;

/** A note on a ticket, from its agent or a supervisor. {@code authorRole} is what to show: "Agent", "Supervisor". */
public record TicketNote(
        long id, String ticketId, long userId, String authorName, String authorRole, String body, Instant createdAt) {}
