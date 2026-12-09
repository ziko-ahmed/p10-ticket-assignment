package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.StrategyName;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "clients")
class ClientEntity {

    @Id
    private String id;

    private String name;

    @Enumerated(EnumType.STRING)
    private StrategyName strategy;

    private boolean active;

    private Instant createdAt;

    protected ClientEntity() {}

    ClientEntity(Client client, Instant createdAt) {
        this.id = client.id();
        this.name = client.name();
        this.strategy = client.strategy();
        this.active = client.active();
        this.createdAt = createdAt;
    }

    void changeStrategy(StrategyName newStrategy) {
        this.strategy = newStrategy;
    }

    void update(Client client) {
        this.name = client.name();
        this.active = client.active();
    }

    Client toDomain() {
        return new Client(id, name, strategy, active);
    }
}
