package io.prosperr.assignment.service;

import static io.prosperr.assignment.support.TestTimes.MONDAY_10AM;
import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** A morning or an afternoon off: the agent gets tickets only in the half they're in. Midday is 1 pm. */
class HalfDayLeaveTest extends IntegrationTest {

    private static final Instant MONDAY_1PM = MONDAY_10AM.plus(Duration.ofHours(3));

    @Autowired
    private AssignmentService assignments;

    @Autowired
    private LeaveService leaves;

    @Autowired
    private TicketMoves moves;

    @Autowired
    private TicketService tickets;

    @Autowired
    private AgentService agents;

    @Autowired
    private ClientService clients;

    @BeforeEach
    void acme() {
        for (String id : List.of("asha", "ravi", "neha")) {
            agents.create(id, Character.toUpperCase(id.charAt(0)) + id.substring(1), null, Set.of());
        }
        clients.create("acme", "Acme", StrategyName.ROUND_ROBIN);
        List.of("asha", "ravi", "neha").forEach(id -> clients.addMember("acme", id));
    }

    private String assign(String ticketId) {
        return assignments.assign(new TicketRequest("acme", ticketId, "claim")).agentId();
    }

    private String reason(String ticketId) {
        return assignments.list("acme", null, null).stream()
                .filter(a -> a.ticketId().equals(ticketId))
                .reduce((first, last) -> last)
                .orElseThrow()
                .reason();
    }

    @Test
    void aMorningOffSkipsHerUntilMiddayThenSheIsBack() {
        leaves.mark("neha", TODAY, null, DayPart.MORNING);

        assertThat(List.of(assign("A-1"), assign("A-2"), assign("A-3"))).containsExactly("asha", "ravi", "asha");
        assertThat(reason("A-3")).contains("skipped Neha (on leave 07 Dec (morning))");

        clock.moveTo(MONDAY_1PM);

        assertThat(List.of(assign("A-4"), assign("A-5"))).containsExactly("ravi", "neha");
    }

    @Test
    void anAfternoonOffLetsHerWorkTheMorningAndMovesHerTicketsAtMidday() {
        leaves.mark("neha", TODAY, null, DayPart.AFTERNOON);

        assertThat(List.of(assign("A-1"), assign("A-2"), assign("A-3"))).containsExactly("asha", "ravi", "neha");
        assertThat(moves.moveOffAgentsOnLeave()).isZero();
        assertThat(tickets.get("A-3").agentId()).isEqualTo("neha");

        clock.moveTo(MONDAY_1PM);

        assertThat(moves.moveOffAgentsOnLeave()).isEqualTo(1);
        assertThat(tickets.get("A-3").agentId()).isIn("asha", "ravi");
        assertThat(reason("A-3")).startsWith("re-assigned: Neha on leave 07 Dec (afternoon)");
        assertThat(List.of(assign("A-4"), assign("A-5"))).doesNotContain("neha");
    }

    @Test
    void anAfternoonOffBookedAfterMiddayMovesHerTicketsAtOnce() {
        assign("A-1");
        assign("A-2");
        assertThat(assign("A-3")).isEqualTo("neha");
        clock.moveTo(MONDAY_1PM.plus(Duration.ofMinutes(30)));

        MarkedLeave marked = leaves.markAndMove("neha", TODAY, null, DayPart.AFTERNOON);

        assertThat(marked.toAgents()).isEqualTo(1);
        assertThat(marked.leave().label()).isEqualTo("07 Dec (afternoon)");
    }

    @Test
    void aHalfDayIsOneDate() {
        assertThatThrownBy(() -> leaves.mark("neha", TODAY, TODAY.plusDays(1), DayPart.MORNING))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("A half day is a single date: leave the end date empty");
        assertThat(leaves.mark("neha", TODAY.plusDays(1), TODAY.plusDays(1), DayPart.MORNING).part())
                .isEqualTo(DayPart.MORNING);
    }

    @Test
    void aHalfDayStillBlocksOtherLeaveThatDay() {
        leaves.mark("neha", TODAY.plusDays(1), null, DayPart.MORNING);

        assertThatThrownBy(() -> leaves.mark("neha", TODAY.plusDays(1), null, DayPart.AFTERNOON))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageStartingWith("Overlaps existing leave 08 Dec (morning)");
    }

    @Test
    void endingAHalfDayTodayCancelsIt() {
        long id = leaves.mark("neha", TODAY, null, DayPart.MORNING).id();

        leaves.end(id);

        assertThat(leaves.upcoming("neha")).isEmpty();
        assertThat(List.of(assign("A-1"), assign("A-2"), assign("A-3"))).contains("neha");
    }
}
