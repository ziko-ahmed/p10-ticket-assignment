package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.Agent;
import java.util.List;

/**
 * An empty ticket_types list means the agent handles every type. Specialties are the types their teams handle; they
 * get those tickets before generalists. Set them by putting the agent in a team.
 */
public record AgentResponse(
        String id, String name, String email, boolean active, List<String> ticketTypes, List<String> specialties) {

    static AgentResponse from(Agent agent) {
        return new AgentResponse(
                agent.id(), agent.name(), agent.email(), agent.active(),
                agent.ticketTypes().stream().sorted().toList(),
                agent.specialties().stream().sorted().toList());
    }
}
