package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.DateRange;
import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.LeaveSource;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "leaves")
class LeaveEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String agentId;

    private LocalDate startDate;

    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    private DayPart dayPart;

    @Enumerated(EnumType.STRING)
    private LeaveSource source;

    private Instant createdAt;

    private Instant cancelledAt;

    protected LeaveEntity() {}

    LeaveEntity(String agentId, DateRange dates, DayPart dayPart, LeaveSource source, Instant createdAt) {
        this.agentId = agentId;
        this.startDate = dates.start();
        this.endDate = dates.end();
        this.dayPart = dayPart;
        this.source = source;
        this.createdAt = createdAt;
    }

    void cancel(Instant at) {
        this.cancelledAt = at;
    }

    void endOn(LocalDate newEnd) {
        this.endDate = newEnd;
    }

    void change(DateRange dates, DayPart part) {
        this.startDate = dates.start();
        this.endDate = dates.end();
        this.dayPart = part;
    }

    Leave toDomain() {
        return new Leave(id, agentId, new DateRange(startDate, endDate), source, dayPart);
    }
}
