package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.HandoverStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface HandoverJpa extends JpaRepository<HandoverEntity, Long> {

    Optional<HandoverEntity> findFirstByTicketIdAndStatus(String ticketId, HandoverStatus status);

    List<HandoverEntity> findByStatusOrderByCreatedAtAsc(HandoverStatus status);

    List<HandoverEntity> findByTicketIdInOrderByIdAsc(Collection<String> ticketIds);
}
