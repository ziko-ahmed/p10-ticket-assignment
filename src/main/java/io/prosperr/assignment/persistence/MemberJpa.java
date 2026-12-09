package io.prosperr.assignment.persistence;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface MemberJpa extends JpaRepository<MemberEntity, MemberId> {

    List<MemberEntity> findByClientIdAndActiveTrueOrderByPositionAsc(String clientId);

    @Query("select coalesce(max(m.position), 0) from MemberEntity m where m.clientId = :clientId")
    int maxPosition(String clientId);

    @Query("select distinct m.clientId from MemberEntity m where m.agentId in :agentIds and m.active = true")
    List<String> clientIdsOf(Collection<String> agentIds);
}
