package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.Team;
import java.util.List;

/** Empty ticket_types or client_ids: the team covers all of them. */
public record TeamResponse(long id, String name, List<String> agentIds, List<Long> leadIds, List<Long> managerIds,
        List<String> ticketTypes, List<String> clientIds) {

    static TeamResponse from(Team team) {
        return new TeamResponse(team.id(), team.name(),
                team.agentIds().stream().sorted().toList(),
                team.leadIds().stream().sorted().toList(),
                team.managerIds().stream().sorted().toList(),
                team.ticketTypes().stream().sorted().toList(),
                team.clientIds().stream().sorted().toList());
    }
}
