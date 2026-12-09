package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.AssignmentStatus;
import io.prosperr.assignment.domain.StrategyName;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "assignments")
class AssignmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String ticketId;

    private String clientId;

    private String ticketType;

    private int weight;

    private String agentId;

    @Enumerated(EnumType.STRING)
    private StrategyName strategy;

    @Enumerated(EnumType.STRING)
    private AssignmentStatus status;

    private String reason;

    private Instant createdAt;

    protected AssignmentEntity() {}

    AssignmentEntity(Assignment assignment) {
        this.ticketId = assignment.ticketId();
        this.clientId = assignment.clientId();
        this.ticketType = assignment.ticketType();
        this.weight = assignment.weight();
        this.agentId = assignment.agentId();
        this.strategy = assignment.strategy();
        this.status = assignment.status();
        this.reason = assignment.reason();
        this.createdAt = assignment.createdAt();
    }

    Long id() {
        return id;
    }

    String agentId() {
        return agentId;
    }

    Assignment toDomain(String agentName) {
        return new Assignment(
                id, ticketId, clientId, ticketType, weight, agentId, agentName,
                strategy, status, reason, createdAt);
    }
}
