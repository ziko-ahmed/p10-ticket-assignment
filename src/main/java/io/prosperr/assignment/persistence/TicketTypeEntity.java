package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.TicketType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ticket_types")
class TicketTypeEntity {

    @Id
    private String code;

    private String name;

    private int weight;

    private boolean active;

    protected TicketTypeEntity() {}

    TicketTypeEntity(TicketType ticketType) {
        this.code = ticketType.code();
        update(ticketType);
    }

    void update(TicketType ticketType) {
        this.name = ticketType.name();
        this.weight = ticketType.weight();
        this.active = ticketType.active();
    }

    TicketType toDomain() {
        return new TicketType(code, name, weight, active);
    }
}
