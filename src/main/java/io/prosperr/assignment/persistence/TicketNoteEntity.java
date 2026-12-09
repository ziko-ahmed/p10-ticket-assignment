package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.TicketNote;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "ticket_notes")
class TicketNoteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String ticketId;
    private long userId;
    private String authorName;
    private String authorRole;
    private String body;
    private Instant createdAt;

    protected TicketNoteEntity() {}

    TicketNoteEntity(TicketNote note) {
        this.ticketId = note.ticketId();
        this.userId = note.userId();
        this.authorName = note.authorName();
        this.authorRole = note.authorRole();
        this.body = note.body();
        this.createdAt = note.createdAt();
    }

    TicketNote toDomain() {
        return new TicketNote(id, ticketId, userId, authorName, authorRole, body, createdAt);
    }
}
