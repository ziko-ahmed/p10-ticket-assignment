package io.prosperr.assignment.domain;

import java.time.Instant;

/** One item on a ticket's checklist, written and ticked off by the ticket's agent. */
public record Subtask(long id, String ticketId, String title, boolean done, int position, Instant createdAt) {}
