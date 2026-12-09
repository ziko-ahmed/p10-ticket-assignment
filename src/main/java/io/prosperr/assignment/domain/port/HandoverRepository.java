package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.HandoverRequest;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HandoverRepository {

    HandoverRequest add(HandoverRequest request);

    Optional<HandoverRequest> get(long requestId);

    Optional<HandoverRequest> pendingFor(String ticketId);

    /** Every pending request, oldest first. */
    List<HandoverRequest> pending();

    /** The newest request for each of these tickets. */
    List<HandoverRequest> latestFor(Collection<String> ticketIds);

    void update(HandoverRequest request);
}
