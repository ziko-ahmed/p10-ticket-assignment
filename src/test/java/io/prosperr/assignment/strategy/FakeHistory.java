package io.prosperr.assignment.strategy;

import io.prosperr.assignment.domain.TimeWindow;
import io.prosperr.assignment.domain.port.AssignmentHistory;
import io.prosperr.assignment.domain.port.LastServed;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

record FakeHistory(LastServed last, Map<String, Integer> work, Map<String, Long> lastIds)
        implements AssignmentHistory {

    static FakeHistory empty() {
        return new FakeHistory(null, Map.of(), Map.of());
    }

    static FakeHistory lastServed(String agentName, int position) {
        return new FakeHistory(new LastServed(agentName, position), Map.of(), Map.of());
    }

    @Override
    public Optional<LastServed> lastServed(String clientId) {
        return Optional.ofNullable(last);
    }

    @Override
    public Map<String, Integer> workBetween(Collection<String> agentIds, TimeWindow window) {
        return only(work, agentIds);
    }

    @Override
    public Map<String, Long> lastAssignmentIds(Collection<String> agentIds) {
        return only(lastIds, agentIds);
    }

    private static <V> Map<String, V> only(Map<String, V> values, Collection<String> agentIds) {
        Map<String, V> kept = new HashMap<>(values);
        kept.keySet().retainAll(agentIds);
        return kept;
    }
}
