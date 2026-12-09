package io.prosperr.assignment.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface TicketTypeJpa extends JpaRepository<TicketTypeEntity, String> {

    List<TicketTypeEntity> findAllByOrderByCodeAsc();

    @Query(value = "select exists (select 1 from assignments where ticket_type = :code)"
            + " or exists (select 1 from tickets where ticket_type = :code)", nativeQuery = true)
    boolean isUsed(String code);
}
