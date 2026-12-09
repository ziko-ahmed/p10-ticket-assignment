package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.TimeWindow;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** Read-only view of past assignments: all that strategies get to see. */
public interface AssignmentHistory {

    Optional<LastServed> lastServed(String clientId);

    /** For agents who started taking tickets partway through today: when that was. Others are left out. */
    default Map<String, Instant> availableFrom(Collection<String> agentIds) {
        return Map.of();
    }

    /** Total ticket-type weight assigned to each agent in the window, across all clients. */
    Map<String, Integer> workBetween(Collection<String> agentIds, TimeWindow window);

    /** Each agent's most recent assignment id. A lower id means they have waited longer. */
    Map<String, Long> lastAssignmentIds(Collection<String> agentIds);
}
