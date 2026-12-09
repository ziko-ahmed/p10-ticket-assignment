package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.StrategyName;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClientRepository {

    void add(Client client, Instant at);

    Optional<Client> get(String clientId);

    /** Locks the client's row until the transaction ends, so assignments for it run one at a time. */
    Optional<Client> getForUpdate(String clientId);

    List<Client> listAll();

    void setStrategy(String clientId, StrategyName strategy);

    /** Saves the name and whether it's active. */
    void update(Client client);

    /** Whether any ticket was ever sent for this client. */
    boolean hasHistory(String clientId);

    /** Only for a client with no history. */
    void delete(String clientId);

    /** Active members whose agent is active, in rotation order. */
    List<Member> members(String clientId);

    Optional<Member> findMember(String clientId, String agentId);

    void addMember(String clientId, String agentId, Instant at);

    void removeMember(String clientId, String agentId);

    /** The clients these agents work for (active memberships only). */
    List<String> clientIdsOf(Collection<String> agentIds);
}
