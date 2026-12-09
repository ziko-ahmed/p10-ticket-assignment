package io.prosperr.assignment.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface AgentJpa extends JpaRepository<AgentEntity, String> {

    @Query(value = "select exists (select 1 from assignments where agent_id = :id)"
            + " or exists (select 1 from tickets where agent_id = :id)"
            + " or exists (select 1 from handover_requests where agent_id = :id)", nativeQuery = true)
    boolean hasHistory(String id);

    @Modifying
    @Query(value = "delete from members where agent_id = :id", nativeQuery = true)
    void deleteMemberships(String id);

    @Modifying
    @Query(value = "delete from leaves where agent_id = :id", nativeQuery = true)
    void deleteLeaves(String id);

    List<AgentEntity> findAllByOrderByNameAsc();
}
