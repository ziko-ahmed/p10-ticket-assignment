package io.prosperr.assignment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class DayPartTest {

    private static final LocalTime MIDDAY = LocalTime.of(13, 0);
    private static final LocalDate DAY = LocalDate.of(2026, 12, 7);

    @Test
    void halvesSplitAtMidday() {
        assertThat(DayPart.MORNING.covers(LocalTime.of(12, 59), MIDDAY)).isTrue();
        assertThat(DayPart.MORNING.covers(MIDDAY, MIDDAY)).isFalse();
        assertThat(DayPart.AFTERNOON.covers(LocalTime.of(12, 59), MIDDAY)).isFalse();
        assertThat(DayPart.AFTERNOON.covers(MIDDAY, MIDDAY)).isTrue();
        assertThat(DayPart.FULL.covers(LocalTime.MIDNIGHT, MIDDAY)).isTrue();
    }

    @Test
    void aLeaveIsAwayOnlyOnItsDatesAndInItsHalf() {
        Leave afternoon = new Leave(1, "neha", new DateRange(DAY, DAY), LeaveSource.MANUAL, DayPart.AFTERNOON);

        assertThat(afternoon.awayAt(DAY, LocalTime.of(15, 0), MIDDAY)).isTrue();
        assertThat(afternoon.awayAt(DAY, LocalTime.of(9, 0), MIDDAY)).isFalse();
        assertThat(afternoon.awayAt(DAY.plusDays(1), LocalTime.of(15, 0), MIDDAY)).isFalse();
        assertThat(afternoon.label()).isEqualTo("07 Dec (afternoon)");
    }

    @Test
    void aHalfDayCannotSpanDates() {
        assertThatThrownBy(() -> new Leave(1, "neha", new DateRange(DAY, DAY.plusDays(1)), LeaveSource.MANUAL,
                DayPart.MORNING)).isInstanceOf(InvalidRequestException.class);
    }
}
