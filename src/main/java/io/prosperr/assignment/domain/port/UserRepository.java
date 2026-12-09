package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.Credentials;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.UserAccount;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface UserRepository {

    UserAccount add(String email, String name, Role role, String agentId, String passwordHash, Instant at);

    Optional<UserAccount> get(long userId);

    Optional<Credentials> credentials(String email);

    boolean exists(String email);

    boolean agentHasLogin(String agentId);

    long count();

    List<UserAccount> listAll();

    /** Saves the email, name, role and whether it's active. */
    void update(UserAccount account);

    /** Whether the person wrote a ticket note or decided a hand-over. */
    boolean hasHistory(long userId);

    /** Only for a login with no history. Their notifications go too. */
    void delete(long userId);

    void setPasswordHash(long userId, String passwordHash);
}
