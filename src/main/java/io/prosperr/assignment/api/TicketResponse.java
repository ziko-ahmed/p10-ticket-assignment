package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.Ticket;
import java.time.Instant;

public record TicketResponse(
        String ticketId,
        String clientId,
        String ticketType,
        String subject,
        String customer,
        String description,
        String priority,
        String agentId,
        String status,
        Instant assignedAt,
        Instant updatedAt) {

    static TicketResponse from(Ticket ticket) {
        return new TicketResponse(
                ticket.id(),
                ticket.clientId(),
                ticket.ticketType(),
                ticket.subject(),
                ticket.customer(),
                ticket.description(),
                WireNames.of(ticket.priority()),
                ticket.agentId(),
                WireNames.of(ticket.status()),
                ticket.assignedAt(),
                ticket.updatedAt());
    }
}
