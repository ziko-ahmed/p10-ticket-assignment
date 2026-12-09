package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.NoAvailableAgentException;
import java.util.Map;

/** Sent with 202 when nobody could take the ticket: it waits in the Queue, and a supervisor assigns it by hand. */
public record QueuedResponse(
        String ticketId, String clientId, String status, String message, Map<String, Object> details) {

    static QueuedResponse from(NoAvailableAgentException e) {
        return new QueuedResponse(
                String.valueOf(e.details().get("ticket_id")),
                String.valueOf(e.details().get("client_id")),
                "in_queue",
                e.getMessage(),
                e.details());
    }
}
