package io.prosperr.assignment.domain;

import java.time.LocalTime;

/** How much of a day a leave covers. A half day splits at midday (1 pm by default, {@code assignment.midday}). */
public enum DayPart {
    FULL("whole day"),
    MORNING("morning"),
    AFTERNOON("afternoon");

    private final String label;

    DayPart(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Whether someone with this leave is away at {@code time}. */
    public boolean covers(LocalTime time, LocalTime midday) {
        return switch (this) {
            case FULL -> true;
            case MORNING -> time.isBefore(midday);
            case AFTERNOON -> !time.isBefore(midday);
        };
    }
}
