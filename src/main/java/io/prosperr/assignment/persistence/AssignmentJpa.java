package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.AssignmentStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface AssignmentJpa extends JpaRepository<AssignmentEntity, Long> {

    Optional<AssignmentEntity> findFirstByTicketIdAndStatus(String ticketId, AssignmentStatus status);

    @Modifying
    @Query("update AssignmentEntity a set a.status = :moved where a.ticketId = :ticketId and a.status = :assigned")
    void markMoved(String ticketId, AssignmentStatus assigned, AssignmentStatus moved);

    @Query("""
            select ag.name as agentName, m.position as memberPosition
            from AssignmentEntity a
            join MemberEntity m on m.clientId = a.clientId and m.agentId = a.agentId
            join AgentEntity ag on ag.id = a.agentId
            where a.clientId = :clientId and a.status = :status
            order by a.id desc""")
    List<LastServedRow> lastServed(String clientId, AssignmentStatus status, Limit limit);

    @Query("""
            select a.agentId as agentId, sum(a.weight) as amount
            from AssignmentEntity a
            where a.agentId in :agentIds and a.status = :status
              and a.createdAt >= :start and a.createdAt < :end
            group by a.agentId""")
    List<AgentAmount> workBetween(
            Collection<String> agentIds, AssignmentStatus status, Instant start, Instant end);

    @Query("""
            select a.agentId as agentId, max(a.id) as amount
            from AssignmentEntity a
            where a.agentId in :agentIds and a.status = :status
            group by a.agentId""")
    List<AgentAmount> lastAssignmentIds(Collection<String> agentIds, AssignmentStatus status);

    interface LastServedRow {
        String getAgentName();

        Integer getMemberPosition();
    }

    interface AgentAmount {
        String getAgentId();

        Long getAmount();
    }
}
