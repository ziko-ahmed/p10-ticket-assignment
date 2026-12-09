package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Ticket.About;

/** A ticket from the main app. What it's about is optional. */
public record TicketRequest(String clientId, String ticketId, String ticketType, About about) {

    public TicketRequest {
        about = about == null ? About.NOTHING : about;
    }

    public TicketRequest(String clientId, String ticketId, String ticketType) {
        this(clientId, ticketId, ticketType, About.NOTHING);
    }

    public TicketRequest(String clientId, String ticketId, String ticketType, String subject, String customer) {
        this(clientId, ticketId, ticketType, new About(subject, customer, null, null));
    }
}
