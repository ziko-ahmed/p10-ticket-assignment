package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Team;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "teams")
class TeamEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private Instant createdAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "team_agents", joinColumns = @JoinColumn(name = "team_id"))
    @Column(name = "agent_id")
    private Set<String> agentIds = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "team_leads", joinColumns = @JoinColumn(name = "team_id"))
    @Column(name = "user_id")
    private Set<Long> leadIds = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "team_managers", joinColumns = @JoinColumn(name = "team_id"))
    @Column(name = "user_id")
    private Set<Long> managerIds = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "team_ticket_types", joinColumns = @JoinColumn(name = "team_id"))
    @Column(name = "ticket_type")
    private Set<String> ticketTypes = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "team_clients", joinColumns = @JoinColumn(name = "team_id"))
    @Column(name = "client_id")
    private Set<String> clientIds = new HashSet<>();

    protected TeamEntity() {}

    TeamEntity(Team team, Instant createdAt) {
        this.createdAt = createdAt;
        update(team);
    }

    void update(Team team) {
        name = team.name();
        replace(agentIds, team.agentIds());
        replace(leadIds, team.leadIds());
        replace(managerIds, team.managerIds());
        replace(ticketTypes, team.ticketTypes());
        replace(clientIds, team.clientIds());
    }

    Team toDomain() {
        return new Team(id, name, agentIds, leadIds, managerIds, ticketTypes, clientIds);
    }

    private static <T> void replace(Set<T> current, Set<T> wanted) {
        current.retainAll(wanted);
        current.addAll(wanted);
    }
}
