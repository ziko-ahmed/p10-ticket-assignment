package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Agent;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "agents")
class AgentEntity {

    @Id
    private String id;

    private String name;

    private String email;

    private boolean active;

    private Instant createdAt;

    private Instant backAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "agent_ticket_types", joinColumns = @JoinColumn(name = "agent_id"))
    @Column(name = "ticket_type")
    private Set<String> ticketTypes = new HashSet<>();

    /** Read-only, never changed here: a database view of the ticket types this agent's teams handle. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "agent_specialties", joinColumns = @JoinColumn(name = "agent_id"))
    @Column(name = "ticket_type")
    private Set<String> specialties = new HashSet<>();

    protected AgentEntity() {}

    AgentEntity(Agent agent, Instant createdAt) {
        this.id = agent.id();
        this.createdAt = createdAt;
        update(agent);
    }

    void update(Agent agent) {
        this.name = agent.name();
        this.email = agent.email();
        this.active = agent.active();
        this.ticketTypes.clear();
        this.ticketTypes.addAll(agent.ticketTypes());
    }

    String id() {
        return id;
    }

    void setBackAt(Instant at) {
        this.backAt = at;
    }

    Instant startedAt() {
        return backAt == null || backAt.isBefore(createdAt) ? createdAt : backAt;
    }

    Agent toDomain() {
        return new Agent(id, name, email, active, ticketTypes, specialties);
    }
}
