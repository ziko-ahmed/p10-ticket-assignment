package io.prosperr.assignment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DateRangeTest {

    private static final LocalDate DEC_7 = LocalDate.of(2026, 12, 7);
    private static final LocalDate DEC_8 = DEC_7.plusDays(1);
    private static final LocalDate DEC_9 = DEC_7.plusDays(2);
    private static final LocalDate DEC_10 = DEC_7.plusDays(3);

    @Test
    void containsBothEnds() {
        DateRange leave = new DateRange(DEC_7, DEC_9);
        assertThat(leave.contains(DEC_7)).isTrue();
        assertThat(leave.contains(DEC_9)).isTrue();
        assertThat(leave.contains(DEC_10)).isFalse();
    }

    @Test
    void overlaps() {
        assertThat(new DateRange(DEC_7, DEC_8).overlaps(new DateRange(DEC_8, DEC_10))).isTrue();
        assertThat(new DateRange(DEC_7, DEC_8).overlaps(new DateRange(DEC_9, DEC_10))).isFalse();
    }

    @Test
    void endBeforeStartIsRejected() {
        assertThatThrownBy(() -> new DateRange(DEC_9, DEC_7)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void label() {
        assertThat(DateRange.single(DEC_7).label()).isEqualTo("07 Dec");
        assertThat(new DateRange(DEC_7, DEC_9).label()).isEqualTo("07 Dec to 09 Dec");
    }
}
