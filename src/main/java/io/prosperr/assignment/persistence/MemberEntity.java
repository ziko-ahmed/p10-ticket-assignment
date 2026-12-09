package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Member;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "members")
@IdClass(MemberId.class)
class MemberEntity {

    @Id
    private String clientId;

    @Id
    private String agentId;

    private int position;

    private boolean active;

    private Instant addedAt;

    protected MemberEntity() {}

    MemberEntity(String clientId, String agentId) {
        this.clientId = clientId;
        this.agentId = agentId;
    }

    String agentId() {
        return agentId;
    }

    void join(int newPosition, Instant at) {
        this.position = newPosition;
        this.active = true;
        this.addedAt = at;
    }

    void leave() {
        this.active = false;
    }

    Member toDomain(Agent agent) {
        return new Member(clientId, agent, position, active);
    }
}
