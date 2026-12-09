package io.prosperr.assignment.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface LeaveJpa extends JpaRepository<LeaveEntity, Long> {

    Optional<LeaveEntity> findByIdAndCancelledAtIsNull(Long id);

    @Query("""
            select l from LeaveEntity l
            where l.agentId = :agentId and l.endDate >= :day and l.cancelledAt is null
            order by l.startDate""")
    List<LeaveEntity> upcoming(String agentId, LocalDate day);

    @Query("""
            select l from LeaveEntity l
            where l.agentId in :agentIds and l.startDate <= :day and l.endDate >= :day
              and l.cancelledAt is null""")
    List<LeaveEntity> onDay(Collection<String> agentIds, LocalDate day);
}
