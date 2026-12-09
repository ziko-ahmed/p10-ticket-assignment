package io.prosperr.assignment.persistence;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface SubtaskJpa extends JpaRepository<SubtaskEntity, Long> {

    List<SubtaskEntity> findByTicketIdOrderByPositionAscIdAsc(String ticketId);

    @Query("select coalesce(max(s.position), 0) from SubtaskEntity s where s.ticketId = :ticketId")
    int lastPosition(String ticketId);

    @Query("""
            select s.ticketId as ticketId, sum(case when s.done then 1 else 0 end) as done, count(s) as total
            from SubtaskEntity s where s.ticketId in :ticketIds group by s.ticketId""")
    List<ProgressRow> progress(Collection<String> ticketIds);

    interface ProgressRow {
        String getTicketId();

        long getDone();

        long getTotal();
    }
}
