package io.prosperr.assignment.strategy;

import static io.prosperr.assignment.strategy.Fixtures.ACME;
import static io.prosperr.assignment.strategy.Fixtures.ASHA;
import static io.prosperr.assignment.strategy.Fixtures.CLOCK;
import static io.prosperr.assignment.strategy.Fixtures.NEHA;
import static io.prosperr.assignment.strategy.Fixtures.RAVI;
import static org.assertj.core.api.Assertions.assertThat;

import io.prosperr.assignment.domain.TimeWindow;
import io.prosperr.assignment.domain.port.AssignmentHistory;
import io.prosperr.assignment.domain.port.LastServed;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LeastLoadedTest {

    private final LeastLoaded leastLoaded = new LeastLoaded(CLOCK);

    @Test
    void picksTheLeastWorkToday() {
        FakeHistory history = new FakeHistory(null, Map.of("asha", 5, "ravi", 2, "neha", 4), Map.of());
        Pick pick = leastLoaded.pick(ACME, List.of(ASHA, RAVI, NEHA), history);
        assertThat(pick.member()).isEqualTo(RAVI);
        assertThat(pick.reason()).contains("Ravi 2, Neha 4, Asha 5");
    }

    @Test
    void tieGoesToWhoeverWaitedLongest() {
        FakeHistory history = new FakeHistory(null, Map.of("asha", 2, "ravi", 2), Map.of("asha", 9L, "ravi", 4L));
        Pick pick = leastLoaded.pick(ACME, List.of(ASHA, RAVI), history);
        assertThat(pick.member()).isEqualTo(RAVI);
        assertThat(pick.reason()).contains("waited longest");
    }

    @Test
    void someoneWithNoTicketsYetGoesFirst() {
        FakeHistory history = new FakeHistory(null, Map.of("asha", 1), Map.of("asha", 1L));
        assertThat(leastLoaded.pick(ACME, List.of(ASHA, NEHA), history).member()).isEqualTo(NEHA);
    }

    @Test
    void someoneWhoStartedLateIsLevelWithTheLeastBusyColleagueNotAtZero() {
        Instant tenAm = CLOCK.instant();
        Instant nineAm = tenAm.minusSeconds(3600);
        AssignmentHistory history = new AssignmentHistory() {
            @Override
            public Optional<LastServed> lastServed(String clientId) {
                return Optional.empty();
            }

            @Override
            public Map<String, Integer> workBetween(Collection<String> agentIds, TimeWindow window) {
                return Map.of("asha", 4, "ravi", 3); // all of it before Neha arrived
            }

            @Override
            public Map<String, Long> lastAssignmentIds(Collection<String> agentIds) {
                return Map.of("asha", 9L, "ravi", 8L);
            }

            @Override
            public Map<String, Instant> availableFrom(Collection<String> agentIds) {
                return Map.of("neha", nineAm);
            }
        };

        Pick pick = leastLoaded.pick(ACME, List.of(ASHA, RAVI, NEHA), history);

        // Level with Ravi at 3, and she has waited longest: one ticket, not three in a row.
        assertThat(pick.member()).isEqualTo(NEHA);
        assertThat(pick.reason()).contains("Neha 3 [3 added for starting late]", "Ravi 3", "Asha 4");
    }
}
