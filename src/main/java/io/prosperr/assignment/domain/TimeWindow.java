package io.prosperr.assignment.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public record TimeWindow(Instant start, Instant end) {

    public static TimeWindow ofDay(LocalDate day, ZoneId zone) {
        return new TimeWindow(
                day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant());
    }
}
