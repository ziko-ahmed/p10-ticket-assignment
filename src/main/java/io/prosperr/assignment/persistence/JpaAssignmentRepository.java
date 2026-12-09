package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.AssignmentStatus;
import io.prosperr.assignment.domain.TimeWindow;
import io.prosperr.assignment.domain.port.AssignmentRepository;
import io.prosperr.assignment.domain.port.LastServed;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

@Repository
public class JpaAssignmentRepository implements AssignmentRepository {

    private static final AssignmentStatus ASSIGNED = AssignmentStatus.ASSIGNED;

    private final AssignmentJpa assignments;
    private final AgentJpa agents;
    private final EntityManager entityManager;

    JpaAssignmentRepository(AssignmentJpa assignments, AgentJpa agents, EntityManager entityManager) {
        this.assignments = assignments;
        this.agents = agents;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Assignment> findAssigned(String ticketId) {
        return assignments.findFirstByTicketIdAndStatus(ticketId, ASSIGNED)
                .map(row -> withNames(List.of(row)).getFirst());
    }

    @Override
    public Assignment add(Assignment assignment) {
        return assignment.withId(assignments.save(new AssignmentEntity(assignment)).id());
    }

    @Override
    public void markMoved(String ticketId) {
        assignments.markMoved(ticketId, ASSIGNED, AssignmentStatus.MOVED);
    }

    @Override
    public List<Assignment> search(String clientId, String agentId, TimeWindow window) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<AssignmentEntity> query = cb.createQuery(AssignmentEntity.class);
        Root<AssignmentEntity> row = query.from(AssignmentEntity.class);

        List<Predicate> where = new ArrayList<>();
        if (clientId != null) {
            where.add(cb.equal(row.get("clientId"), clientId));
        }
        if (agentId != null) {
            where.add(cb.equal(row.get("agentId"), agentId));
        }
        if (window != null) {
            where.add(cb.greaterThanOrEqualTo(row.<Instant>get("createdAt"), window.start()));
            where.add(cb.lessThan(row.<Instant>get("createdAt"), window.end()));
        }
        query.select(row).where(where.toArray(Predicate[]::new)).orderBy(cb.asc(row.get("id")));
        return withNames(entityManager.createQuery(query).getResultList());
    }

    @Override
    public Optional<LastServed> lastServed(String clientId) {
        return assignments.lastServed(clientId, ASSIGNED, Limit.of(1)).stream()
                .findFirst()
                .map(last -> new LastServed(last.getAgentName(), last.getMemberPosition()));
    }

    @Override
    public Map<String, Integer> workBetween(Collection<String> agentIds, TimeWindow window) {
        if (agentIds.isEmpty()) {
            return Map.of();
        }
        return assignments.workBetween(agentIds, ASSIGNED, window.start(), window.end()).stream()
                .collect(Collectors.toMap(
                        AssignmentJpa.AgentAmount::getAgentId, total -> total.getAmount().intValue()));
    }

    @Override
    public Map<String, Long> lastAssignmentIds(Collection<String> agentIds) {
        if (agentIds.isEmpty()) {
            return Map.of();
        }
        return assignments.lastAssignmentIds(agentIds, ASSIGNED).stream()
                .collect(Collectors.toMap(
                        AssignmentJpa.AgentAmount::getAgentId, AssignmentJpa.AgentAmount::getAmount));
    }

    private List<Assignment> withNames(List<AssignmentEntity> rows) {
        List<String> agentIds = rows.stream()
                .map(AssignmentEntity::agentId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, String> names = agents.findAllById(agentIds).stream()
                .map(AgentEntity::toDomain)
                .collect(Collectors.toMap(Agent::id, Agent::name));
        return rows.stream().map(row -> row.toDomain(names.get(row.agentId()))).toList();
    }
}
