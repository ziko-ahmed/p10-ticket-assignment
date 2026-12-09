package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.Agent;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AgentRepository {

    void add(Agent agent, Instant at);

    Optional<Agent> get(String agentId);

    List<Agent> listAll();

    void update(Agent agent);

    /** The agent starts taking tickets again at this moment. */
    void markBack(String agentId, Instant at);

    /** The latest of when each agent was added and when they last came back. */
    Map<String, Instant> startedAt(Collection<String> agentIds);

    /** Whether the agent was ever given a ticket or asked for a hand-over. */
    boolean hasHistory(String agentId);

    /** Only for an agent with no history and no login. Their memberships and leave go too. */
    void delete(String agentId);
}
