package io.prosperr.assignment.support;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public final class TestTimes {

    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    public static final LocalDate TODAY = LocalDate.of(2026, 12, 7);
    public static final Instant MONDAY_10AM = OffsetDateTime.parse("2026-12-07T10:00:00+05:30").toInstant();

    private TestTimes() {}
}
