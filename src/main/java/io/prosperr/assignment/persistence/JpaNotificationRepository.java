package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Notification;
import io.prosperr.assignment.domain.NotificationKind;
import io.prosperr.assignment.domain.port.NotificationRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

@Repository
public class JpaNotificationRepository implements NotificationRepository {

    private final NotificationJpa notifications;

    JpaNotificationRepository(NotificationJpa notifications) {
        this.notifications = notifications;
    }

    @Override
    public void add(Notification notification) {
        notifications.save(new NotificationEntity(notification));
    }

    @Override
    public List<Notification> recent(long userId, int limit) {
        return notifications.recent(userId, Limit.of(limit)).stream().map(NotificationEntity::toDomain).toList();
    }

    @Override
    public long unread(long userId) {
        return notifications.countByUserIdAndReadAtIsNull(userId);
    }

    @Override
    public void markAllRead(long userId, Instant at) {
        notifications.markAllRead(userId, at);
    }

    @Override
    public boolean sentSince(NotificationKind kind, String ticketId, Instant since) {
        return notifications.existsByKindAndTicketIdAndCreatedAtGreaterThanEqual(kind, ticketId, since);
    }
}
