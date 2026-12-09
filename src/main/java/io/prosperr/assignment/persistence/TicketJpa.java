package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.TicketStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface TicketJpa extends JpaRepository<TicketEntity, String> {

    @Query("""
            select t from TicketEntity t
            where t.agentId = :agentId and (t.status not in :done or t.updatedAt >= :since)
            order by t.assignedAt desc""")
    List<TicketEntity> forAgent(String agentId, Collection<TicketStatus> done, Instant since);

    @Query("""
            select t from TicketEntity t
            where t.status not in :done or t.updatedAt >= :since
            order by t.assignedAt asc""")
    List<TicketEntity> current(Collection<TicketStatus> done, Instant since);

    List<TicketEntity> findByIdIn(Collection<String> ids);

    List<TicketEntity> findByStatusOrderByUpdatedAtAsc(TicketStatus status);

    @Query("""
            select t from TicketEntity t
            where t.agentId in :agentIds and t.status not in :done
            order by t.assignedAt asc""")
    List<TicketEntity> openFor(Collection<String> agentIds, Collection<TicketStatus> done);

    @Query("select distinct t.agentId from TicketEntity t where t.status = :status")
    List<String> agentsWithStatus(TicketStatus status);
}
