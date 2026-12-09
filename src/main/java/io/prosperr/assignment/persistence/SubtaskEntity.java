package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Subtask;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "subtasks")
class SubtaskEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String ticketId;
    private String title;
    private boolean done;
    private int position;
    private Instant createdAt;

    protected SubtaskEntity() {}

    SubtaskEntity(String ticketId, String title, int position, Instant createdAt) {
        this.ticketId = ticketId;
        this.title = title;
        this.position = position;
        this.createdAt = createdAt;
    }

    void setDone(boolean done) {
        this.done = done;
    }

    Subtask toDomain() {
        return new Subtask(id, ticketId, title, done, position, createdAt);
    }
}
