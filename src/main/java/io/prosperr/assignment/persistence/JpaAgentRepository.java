package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.port.AgentRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
public class JpaAgentRepository implements AgentRepository {

    private final AgentJpa agents;

    JpaAgentRepository(AgentJpa agents) {
        this.agents = agents;
    }

    @Override
    public void add(Agent agent, Instant at) {
        agents.save(new AgentEntity(agent, at));
    }

    @Override
    public Optional<Agent> get(String agentId) {
        return agents.findById(agentId).map(AgentEntity::toDomain);
    }

    @Override
    public List<Agent> listAll() {
        return agents.findAllByOrderByNameAsc().stream().map(AgentEntity::toDomain).toList();
    }

    @Override
    public void update(Agent agent) {
        agents.findById(agent.id()).ifPresent(row -> row.update(agent));
    }

    @Override
    public void markBack(String agentId, Instant at) {
        agents.findById(agentId).ifPresent(row -> row.setBackAt(at));
    }

    @Override
    public Map<String, Instant> startedAt(Collection<String> agentIds) {
        return agents.findAllById(agentIds).stream()
                .collect(Collectors.toMap(AgentEntity::id, AgentEntity::startedAt));
    }

    @Override
    public boolean hasHistory(String agentId) {
        return agents.hasHistory(agentId);
    }

    @Override
    public void delete(String agentId) {
        agents.deleteMemberships(agentId);
        agents.deleteLeaves(agentId);
        agents.deleteById(agentId);
    }
}
