package io.prosperr.assignment.persistence;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface TicketNoteJpa extends JpaRepository<TicketNoteEntity, Long> {

    List<TicketNoteEntity> findByTicketIdOrderByIdAsc(String ticketId);

    @Query("select n.ticketId as ticketId, count(n) as total from TicketNoteEntity n "
            + "where n.ticketId in :ticketIds group by n.ticketId")
    List<CountRow> counts(Collection<String> ticketIds);

    interface CountRow {
        String getTicketId();

        long getTotal();
    }
}
