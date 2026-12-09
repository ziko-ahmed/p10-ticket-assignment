package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.HandoverRequest;
import io.prosperr.assignment.domain.Notification;
import io.prosperr.assignment.domain.Ticket;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** What supervisors act on: tickets nobody could take, hand-over requests, and who holds which open tickets. */
public record QueueView(
        List<Waiting> waiting,
        List<Handover> handovers,
        List<AgentLoad> workload,
        List<Choice> available,
        List<Notification> notifications) {

    /** {@code overdue}: it has waited long enough to go to the manager. */
    public record Waiting(Ticket ticket, String clientName, boolean overdue) {}

    public record Handover(
            HandoverRequest request, Ticket ticket, String agentName, String clientName, boolean overdue) {}

    /** An open ticket with the names to show next to it. */
    public record OpenTicket(Ticket ticket, String clientName) {}

    /** One agent and the open tickets they hold. {@code onLeave} is their leave label today, or null. */
    public record AgentLoad(Agent agent, String onLeave, List<OpenTicket> tickets) {

        /** How many of their open tickets come from each client, by client name. */
        public Map<String, Long> perClient() {
            return tickets.stream()
                    .collect(Collectors.groupingBy(OpenTicket::clientName, TreeMap::new, Collectors.counting()));
        }
    }

    /** Someone who can take a ticket today: active and not on leave. */
    public record Choice(Agent agent, Set<String> clientIds) {

        public boolean worksFor(String clientId) {
            return clientIds.contains(clientId);
        }
    }
}
