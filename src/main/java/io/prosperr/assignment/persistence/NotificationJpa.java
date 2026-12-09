package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.NotificationKind;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface NotificationJpa extends JpaRepository<NotificationEntity, Long> {

    @Query("""
            select n from NotificationEntity n where n.userId = :userId
            order by case when n.readAt is null then 0 else 1 end, n.id desc""")
    List<NotificationEntity> recent(long userId, Limit limit);

    long countByUserIdAndReadAtIsNull(long userId);

    boolean existsByKindAndTicketIdAndCreatedAtGreaterThanEqual(NotificationKind kind, String ticketId, Instant since);

    @Modifying
    @Query("update NotificationEntity n set n.readAt = :at where n.userId = :userId and n.readAt is null")
    void markAllRead(long userId, Instant at);
}
