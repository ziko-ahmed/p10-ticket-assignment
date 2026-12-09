package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.Team;
import java.util.List;
import java.util.Optional;

public interface TeamRepository {

    List<Team> listAll();

    Optional<Team> get(long teamId);

    Optional<Team> named(String name);

    /** Saves a new team (id ignored) and returns it with its id. */
    Team add(Team team);

    void update(Team team);

    void delete(long teamId);
}
