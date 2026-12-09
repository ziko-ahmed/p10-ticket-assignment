package io.prosperr.assignment.support;

import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.service.TeamService;
import java.util.Set;

/** Builds a team in one line, for tests. */
public final class Teams {

    private Teams() {}

    /** A team covering everything. {@code lead} and {@code manager} may be null. */
    public static Team team(TeamService teams, String name, Long lead, Long manager, String... agentIds) {
        Team team = teams.create(name);
        return teams.update(team.id(), null, Set.of(agentIds),
                lead == null ? Set.of() : Set.of(lead), manager == null ? Set.of() : Set.of(manager), null, null);
    }
}
