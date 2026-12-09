package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.TimeWindow;
import io.prosperr.assignment.domain.port.AssignmentHistory;
import io.prosperr.assignment.domain.port.LastServed;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** The assignment log, plus who only started taking tickets partway through today. */
record TodaysHistory(AssignmentHistory log, AwayNow away) implements AssignmentHistory {

    @Override
    public Optional<LastServed> lastServed(String clientId) {
        return log.lastServed(clientId);
    }

    @Override
    public Map<String, Integer> workBetween(Collection<String> agentIds, TimeWindow window) {
        return log.workBetween(agentIds, window);
    }

    @Override
    public Map<String, Long> lastAssignmentIds(Collection<String> agentIds) {
        return log.lastAssignmentIds(agentIds);
    }

    @Override
    public Map<String, Instant> availableFrom(Collection<String> agentIds) {
        return away.startedToday(agentIds);
    }
}
