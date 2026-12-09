package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.port.TeamRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaTeamRepository implements TeamRepository {

    private final TeamJpa teams;
    private final Clock clock;

    JpaTeamRepository(TeamJpa teams, Clock clock) {
        this.teams = teams;
        this.clock = clock;
    }

    @Override
    public List<Team> listAll() {
        return teams.findAllByOrderByNameAsc().stream().map(TeamEntity::toDomain).toList();
    }

    @Override
    public Optional<Team> get(long teamId) {
        return teams.findById(teamId).map(TeamEntity::toDomain);
    }

    @Override
    public Optional<Team> named(String name) {
        return teams.findByNameIgnoreCase(name).map(TeamEntity::toDomain);
    }

    @Override
    public Team add(Team team) {
        return teams.saveAndFlush(new TeamEntity(team, Instant.now(clock))).toDomain();
    }

    @Override
    public void update(Team team) {
        teams.findById(team.id()).ifPresent(row -> row.update(team));
    }

    @Override
    public void delete(long teamId) {
        teams.deleteById(teamId);
    }
}
