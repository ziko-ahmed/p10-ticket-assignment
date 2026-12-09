package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.HandoverRequest;
import io.prosperr.assignment.domain.HandoverStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "handover_requests")
class HandoverEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String ticketId;
    private String agentId;
    private String reason;

    @Enumerated(EnumType.STRING)
    private HandoverStatus status;

    private String answer;
    private Long decidedBy;
    private Instant createdAt;
    private Instant decidedAt;

    protected HandoverEntity() {}

    HandoverEntity(HandoverRequest request) {
        this.ticketId = request.ticketId();
        this.agentId = request.agentId();
        this.reason = request.reason();
        this.createdAt = request.createdAt();
        update(request);
    }

    void update(HandoverRequest request) {
        this.status = request.status();
        this.answer = request.answer();
        this.decidedBy = request.decidedBy();
        this.decidedAt = request.decidedAt();
    }

    HandoverRequest toDomain() {
        return new HandoverRequest(id, ticketId, agentId, reason, status, answer, decidedBy, createdAt, decidedAt);
    }
}
