package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.HandoverRequest;
import io.prosperr.assignment.domain.HandoverStatus;
import io.prosperr.assignment.domain.port.HandoverRepository;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaHandoverRepository implements HandoverRepository {

    private final HandoverJpa requests;

    JpaHandoverRepository(HandoverJpa requests) {
        this.requests = requests;
    }

    @Override
    public HandoverRequest add(HandoverRequest request) {
        return requests.save(new HandoverEntity(request)).toDomain();
    }

    @Override
    public Optional<HandoverRequest> get(long requestId) {
        return requests.findById(requestId).map(HandoverEntity::toDomain);
    }

    @Override
    public Optional<HandoverRequest> pendingFor(String ticketId) {
        return requests.findFirstByTicketIdAndStatus(ticketId, HandoverStatus.PENDING).map(HandoverEntity::toDomain);
    }

    @Override
    public List<HandoverRequest> pending() {
        return requests.findByStatusOrderByCreatedAtAsc(HandoverStatus.PENDING).stream()
                .map(HandoverEntity::toDomain)
                .toList();
    }

    @Override
    public List<HandoverRequest> latestFor(Collection<String> ticketIds) {
        if (ticketIds.isEmpty()) {
            return List.of();
        }
        Map<String, HandoverRequest> latest = new LinkedHashMap<>();
        requests.findByTicketIdInOrderByIdAsc(ticketIds).stream()
                .map(HandoverEntity::toDomain)
                .forEach(request -> latest.put(request.ticketId(), request));
        return List.copyOf(latest.values());
    }

    @Override
    public void update(HandoverRequest request) {
        requests.findById(request.id()).ifPresent(row -> row.update(request));
    }
}
