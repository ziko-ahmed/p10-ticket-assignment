package io.prosperr.assignment.strategy;

import static io.prosperr.assignment.strategy.Fixtures.ACME;
import static io.prosperr.assignment.strategy.Fixtures.ASHA;
import static io.prosperr.assignment.strategy.Fixtures.CLOCK;
import static io.prosperr.assignment.strategy.Fixtures.NEHA;
import static io.prosperr.assignment.strategy.Fixtures.RAVI;
import static org.assertj.core.api.Assertions.assertThat;

import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.port.LastServed;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Every strategy must keep the same contract, so any one can stand in for another. */
class StrategyContractTest {

    static Stream<Arguments> cases() {
        List<AssignmentStrategy> strategies = List.of(new RoundRobin(), new LeastLoaded(CLOCK));
        List<FakeHistory> histories = List.of(
                FakeHistory.empty(),
                new FakeHistory(
                        new LastServed("Ravi", 2), Map.of("asha", 3, "ravi", 1), Map.of("asha", 4L, "ravi", 9L)));
        List<List<Member>> candidateLists = List.of(List.of(ASHA), List.of(ASHA, NEHA), List.of(ASHA, RAVI, NEHA));
        return strategies.stream().flatMap(strategy -> histories.stream().flatMap(history -> candidateLists.stream()
                .map(candidates -> Arguments.of(strategy, history, candidates))));
    }

    @ParameterizedTest
    @MethodSource("cases")
    void returnsOneOfTheCandidatesWithAReason(
            AssignmentStrategy strategy, FakeHistory history, List<Member> candidates) {
        Pick pick = strategy.pick(ACME, candidates, history);
        assertThat(candidates).contains(pick.member());
        assertThat(pick.reason()).startsWith(strategy.name().name().toLowerCase(Locale.ROOT));
    }
}
