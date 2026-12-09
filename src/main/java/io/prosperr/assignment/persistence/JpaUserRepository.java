package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Credentials;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.domain.port.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
public class JpaUserRepository implements UserRepository {

    private final UserJpa users;

    JpaUserRepository(UserJpa users) {
        this.users = users;
    }

    @Override
    public UserAccount add(String email, String name, Role role, String agentId, String passwordHash, Instant at) {
        return users.save(new UserEntity(email, name, role, agentId, passwordHash, at)).toDomain();
    }

    @Override
    public Optional<UserAccount> get(long userId) {
        return users.findById(userId).map(UserEntity::toDomain);
    }

    @Override
    public Optional<Credentials> credentials(String email) {
        return users.findByEmail(email).map(UserEntity::toCredentials);
    }

    @Override
    public boolean exists(String email) {
        return users.existsByEmail(email);
    }

    @Override
    public boolean agentHasLogin(String agentId) {
        return users.existsByAgentId(agentId);
    }

    @Override
    public long count() {
        return users.count();
    }

    @Override
    public List<UserAccount> listAll() {
        return users.findAllByOrderByNameAsc().stream().map(UserEntity::toDomain).toList();
    }

    @Override
    public void update(UserAccount account) {
        users.findById(account.id()).ifPresent(row -> row.update(account));
    }

    @Override
    public boolean hasHistory(long userId) {
        return users.hasHistory(userId);
    }

    @Override
    public void delete(long userId) {
        users.deleteNotifications(userId);
        users.deleteById(userId);
    }

    @Override
    public void setPasswordHash(long userId, String passwordHash) {
        users.findById(userId).ifPresent(row -> row.setPasswordHash(passwordHash));
    }
}
