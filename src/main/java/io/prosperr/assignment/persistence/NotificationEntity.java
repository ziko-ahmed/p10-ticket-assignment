package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Notification;
import io.prosperr.assignment.domain.NotificationKind;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "notifications")
class NotificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private long userId;

    @Enumerated(EnumType.STRING)
    private NotificationKind kind;

    private String ticketId;
    private String message;
    private Instant createdAt;
    private Instant readAt;

    protected NotificationEntity() {}

    NotificationEntity(Notification notification) {
        this.userId = notification.userId();
        this.kind = notification.kind();
        this.ticketId = notification.ticketId();
        this.message = notification.message();
        this.createdAt = notification.createdAt();
    }

    Notification toDomain() {
        return new Notification(id, userId, kind, ticketId, message, createdAt, readAt != null);
    }
}
