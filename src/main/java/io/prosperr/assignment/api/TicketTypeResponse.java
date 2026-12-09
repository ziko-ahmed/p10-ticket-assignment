package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.TicketType;

public record TicketTypeResponse(String code, String name, int weight, boolean active) {

    static TicketTypeResponse from(TicketType ticketType) {
        return new TicketTypeResponse(
                ticketType.code(), ticketType.name(), ticketType.weight(), ticketType.active());
    }
}
