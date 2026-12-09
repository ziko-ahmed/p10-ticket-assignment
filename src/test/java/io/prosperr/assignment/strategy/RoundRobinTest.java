package io.prosperr.assignment.strategy;

import static io.prosperr.assignment.strategy.Fixtures.ACME;
import static io.prosperr.assignment.strategy.Fixtures.ASHA;
import static io.prosperr.assignment.strategy.Fixtures.NEHA;
import static io.prosperr.assignment.strategy.Fixtures.RAVI;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RoundRobinTest {

    private final RoundRobin roundRobin = new RoundRobin();

    @Test
    void startsAtTheTop() {
        assertThat(roundRobin.pick(ACME, List.of(ASHA, RAVI, NEHA), FakeHistory.empty()).member()).isEqualTo(ASHA);
    }

    @Test
    void takesTheNextAfterTheLastServed() {
        FakeHistory history = FakeHistory.lastServed("Asha", 1);
        assertThat(roundRobin.pick(ACME, List.of(ASHA, RAVI, NEHA), history).member()).isEqualTo(RAVI);
    }

    @Test
    void wrapsAround() {
        FakeHistory history = FakeHistory.lastServed("Neha", 3);
        assertThat(roundRobin.pick(ACME, List.of(ASHA, RAVI, NEHA), history).member()).isEqualTo(ASHA);
    }

    @Test
    void carriesOnWhenTheLastServedIsNowAway() {
        FakeHistory history = FakeHistory.lastServed("Ravi", 2);
        assertThat(roundRobin.pick(ACME, List.of(ASHA, NEHA), history).member()).isEqualTo(NEHA);
    }
}
