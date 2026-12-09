package io.prosperr.assignment.service;

import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.support.IntegrationTest;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LeaveServiceTest extends IntegrationTest {

    private static final LocalDate DEC_6 = TODAY.minusDays(1);
    private static final LocalDate DEC_8 = TODAY.plusDays(1);
    private static final LocalDate DEC_9 = TODAY.plusDays(2);

    @Autowired
    private LeaveService leaves;

    @Autowired
    private AgentService agents;

    @BeforeEach
    void neha() {
        agents.create("neha", "Neha", null, Set.of());
    }

    @Test
    void singleDayLeave() {
        Leave leave = leaves.mark("neha", DEC_8, null);
        assertThat(leave.dates().start()).isEqualTo(DEC_8);
        assertThat(leave.dates().end()).isEqualTo(DEC_8);
    }

    @Test
    void leaveEntirelyInThePastIsRejected() {
        assertThatThrownBy(() -> leaves.mark("neha", DEC_6, null)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void overlappingLeaveIsRejected() {
        leaves.mark("neha", TODAY, DEC_8);
        assertThatThrownBy(() -> leaves.mark("neha", DEC_8, DEC_9)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void endingLeaveThatHasNotStartedCancelsIt() {
        Leave leave = leaves.mark("neha", DEC_8, DEC_9);
        leaves.end(leave.id());
        assertThat(leaves.upcoming("neha")).isEmpty();
    }

    @Test
    void endingOngoingLeaveCutsItToYesterday() {
        Leave leave = leaves.mark("neha", DEC_6, DEC_9);
        leaves.end(leave.id());
        assertThat(leaves.upcoming("neha")).isEmpty();
        leaves.mark("neha", TODAY, null);
    }

    @Test
    void leaveForAnUnknownAgent() {
        assertThatThrownBy(() -> leaves.mark("nobody", TODAY, null)).isInstanceOf(NotFoundException.class);
    }
}
