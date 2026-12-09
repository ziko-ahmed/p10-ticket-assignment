package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Credentials;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.UserAccount;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "users")
class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String email;
    private String name;

    @Enumerated(EnumType.STRING)
    private Role role;

    private String agentId;
    private String passwordHash;
    private boolean active;
    private Instant createdAt;

    protected UserEntity() {}

    UserEntity(String email, String name, Role role, String agentId, String passwordHash, Instant createdAt) {
        this.email = email;
        this.name = name;
        this.role = role;
        this.agentId = agentId;
        this.passwordHash = passwordHash;
        this.active = true;
        this.createdAt = createdAt;
    }

    void update(UserAccount account) {
        this.email = account.email();
        this.name = account.name();
        this.role = account.role();
        this.active = account.active();
    }

    void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    Long id() {
        return id;
    }

    UserAccount toDomain() {
        return new UserAccount(id, email, name, role, agentId, active);
    }

    Credentials toCredentials() {
        return new Credentials(toDomain(), passwordHash);
    }
}
