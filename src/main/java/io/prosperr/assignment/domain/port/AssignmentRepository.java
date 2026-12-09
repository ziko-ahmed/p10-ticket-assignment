package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.TimeWindow;
import java.util.List;
import java.util.Optional;

public interface AssignmentRepository extends AssignmentHistory {

    Optional<Assignment> findAssigned(String ticketId);

    Assignment add(Assignment assignment);

    /** The ticket's current owner record becomes MOVED: the ticket now belongs to someone else, or to nobody. */
    void markMoved(String ticketId);

    /** Every filter is optional: pass null to leave it out. */
    List<Assignment> search(String clientId, String agentId, TimeWindow window);
}
