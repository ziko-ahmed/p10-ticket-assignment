package io.prosperr.assignment.domain;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public record DateRange(LocalDate start, LocalDate end) {

    private static final DateTimeFormatter LABEL = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);

    public DateRange {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (end.isBefore(start)) {
            throw new InvalidRequestException(
                    "Leave can't end before it starts",
                    Map.of("start_date", start.toString(), "end_date", end.toString()));
        }
    }

    public static DateRange single(LocalDate day) {
        return new DateRange(day, day);
    }

    public boolean contains(LocalDate day) {
        return !day.isBefore(start) && !day.isAfter(end);
    }

    public boolean overlaps(DateRange other) {
        return !start.isAfter(other.end) && !other.start.isAfter(end);
    }

    public String label() {
        if (start.equals(end)) {
            return LABEL.format(start);
        }
        return LABEL.format(start) + " to " + LABEL.format(end);
    }
}
