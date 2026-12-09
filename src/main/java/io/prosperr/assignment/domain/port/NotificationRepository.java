package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.Notification;
import io.prosperr.assignment.domain.NotificationKind;
import java.time.Instant;
import java.util.List;

public interface NotificationRepository {

    void add(Notification notification);

    /** Unread first, then the newest read ones, up to {@code limit}. */
    List<Notification> recent(long userId, int limit);

    long unread(long userId);

    void markAllRead(long userId, Instant at);

    /** Whether a notification of this kind about this ticket was sent at or after {@code since}. */
    boolean sentSince(NotificationKind kind, String ticketId, Instant since);
}
