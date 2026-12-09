package io.prosperr.assignment.domain;

import java.time.LocalDate;
import java.time.LocalTime;

/** Time off for one agent, across all their clients. A half day ({@code part}) is always a single date. */
public record Leave(long id, String agentId, DateRange dates, LeaveSource source, DayPart part) {

    public Leave {
        if (part != DayPart.FULL && !dates.start().equals(dates.end())) {
            throw new InvalidRequestException("A half day is a single date");
        }
    }

    public Leave(long id, String agentId, DateRange dates, LeaveSource source) {
        this(id, agentId, dates, source, DayPart.FULL);
    }

    /** "07 Dec", "07 Dec – 09 Dec", or "07 Dec (afternoon)". */
    public String label() {
        return part == DayPart.FULL ? dates.label() : dates.label() + " (" + part.label() + ")";
    }

    /** Whether the agent is away at this moment of this day. */
    public boolean awayAt(LocalDate day, LocalTime time, LocalTime midday) {
        return dates.contains(day) && part.covers(time, midday);
    }
}
