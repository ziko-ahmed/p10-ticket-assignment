package io.prosperr.assignment.domain;

import java.util.Set;

/**
 * A named group of agents, with leads (supervisors, who hear first) and managers (who hear escalations). Anyone can
 * be in several teams. {@code ticketTypes}: what the team is for, like refunds; its agents are specialists in those
 * types and get them first. {@code clientIds} narrows whose alerts it gets. Empty means all.
 */
public record Team(
        long id,
        String name,
        Set<String> agentIds,
        Set<Long> leadIds,
        Set<Long> managerIds,
        Set<String> ticketTypes,
        Set<String> clientIds) {

    public Team {
        agentIds = Set.copyOf(agentIds);
        leadIds = Set.copyOf(leadIds);
        managerIds = Set.copyOf(managerIds);
        ticketTypes = Set.copyOf(ticketTypes);
        clientIds = Set.copyOf(clientIds);
    }

    /** A null client or type matches any team. */
    public boolean covers(String clientId, String ticketType) {
        return (clientId == null || clientIds.isEmpty() || clientIds.contains(clientId))
                && (ticketType == null || ticketTypes.isEmpty() || ticketTypes.contains(ticketType));
    }

    public boolean has(String agentId) {
        return agentIds.contains(agentId);
    }

    public Team withName(String newName) {
        return new Team(id, newName, agentIds, leadIds, managerIds, ticketTypes, clientIds);
    }

    public Team withPeople(Set<String> agents, Set<Long> leads, Set<Long> managers) {
        return new Team(id, name, agents, leads, managers, ticketTypes, clientIds);
    }

    public Team withScope(Set<String> types, Set<String> clients) {
        return new Team(id, name, agentIds, leadIds, managerIds, types, clients);
    }
}
