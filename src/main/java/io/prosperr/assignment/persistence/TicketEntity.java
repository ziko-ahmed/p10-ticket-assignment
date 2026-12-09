package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Priority;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "tickets")
class TicketEntity {

    @Id
    @Column(name = "ticket_id")
    private String id;

    private String clientId;
    private String ticketType;
    private String subject;
    private String customer;
    private String description;

    @Enumerated(EnumType.STRING)
    private Priority priority;

    private String agentId;

    @Enumerated(EnumType.STRING)
    private TicketStatus status;

    private Instant assignedAt;
    private Instant updatedAt;

    protected TicketEntity() {}

    TicketEntity(Ticket ticket) {
        this.id = ticket.id();
        this.clientId = ticket.clientId();
        this.ticketType = ticket.ticketType();
        this.subject = ticket.subject();
        this.customer = ticket.customer();
        this.description = ticket.description();
        update(ticket);
    }

    void update(Ticket ticket) {
        this.priority = ticket.priority();
        this.assignedAt = ticket.assignedAt();
        this.agentId = ticket.agentId();
        this.status = ticket.status();
        this.updatedAt = ticket.updatedAt();
    }

    String id() {
        return id;
    }

    TicketStatus status() {
        return status;
    }

    Ticket toDomain() {
        return new Ticket(id, clientId, ticketType, subject, customer, description, priority, agentId, status,
                assignedAt, updatedAt);
    }
}
