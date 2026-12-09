package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.port.ClientRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
public class JpaClientRepository implements ClientRepository {

    private final ClientJpa clients;
    private final MemberJpa members;
    private final AgentJpa agents;

    JpaClientRepository(ClientJpa clients, MemberJpa members, AgentJpa agents) {
        this.clients = clients;
        this.members = members;
        this.agents = agents;
    }

    @Override
    public void add(Client client, Instant at) {
        clients.save(new ClientEntity(client, at));
    }

    @Override
    public Optional<Client> get(String clientId) {
        return clients.findById(clientId).map(ClientEntity::toDomain);
    }

    @Override
    public Optional<Client> getForUpdate(String clientId) {
        return clients.findForUpdate(clientId).map(ClientEntity::toDomain);
    }

    @Override
    public List<Client> listAll() {
        return clients.findAllByOrderByNameAsc().stream().map(ClientEntity::toDomain).toList();
    }

    @Override
    public void setStrategy(String clientId, StrategyName strategy) {
        clients.findById(clientId).ifPresent(client -> client.changeStrategy(strategy));
    }

    @Override
    public void update(Client client) {
        clients.findById(client.id()).ifPresent(row -> row.update(client));
    }

    @Override
    public boolean hasHistory(String clientId) {
        return clients.hasHistory(clientId);
    }

    @Override
    public void delete(String clientId) {
        clients.deleteMembers(clientId);
        clients.deleteById(clientId);
    }

    @Override
    public List<Member> members(String clientId) {
        List<MemberEntity> rows = members.findByClientIdAndActiveTrueOrderByPositionAsc(clientId);
        Map<String, Agent> agentsById = agents.findAllById(rows.stream().map(MemberEntity::agentId).toList())
                .stream()
                .map(AgentEntity::toDomain)
                .collect(Collectors.toMap(Agent::id, Function.identity()));
        return rows.stream()
                .map(row -> row.toDomain(agentsById.get(row.agentId())))
                .filter(member -> member.agent().active())
                .toList();
    }

    @Override
    public Optional<Member> findMember(String clientId, String agentId) {
        return members.findById(new MemberId(clientId, agentId))
                .flatMap(row -> agents.findById(agentId).map(agent -> row.toDomain(agent.toDomain())));
    }

    @Override
    public void addMember(String clientId, String agentId, Instant at) {
        int nextPosition = members.maxPosition(clientId) + 1;
        MemberEntity row = members.findById(new MemberId(clientId, agentId))
                .orElseGet(() -> new MemberEntity(clientId, agentId));
        row.join(nextPosition, at);
        members.save(row);
    }

    @Override
    public void removeMember(String clientId, String agentId) {
        members.findById(new MemberId(clientId, agentId)).ifPresent(MemberEntity::leave);
    }

    @Override
    public List<String> clientIdsOf(Collection<String> agentIds) {
        return agentIds.isEmpty() ? List.of() : members.clientIdsOf(agentIds);
    }
}
