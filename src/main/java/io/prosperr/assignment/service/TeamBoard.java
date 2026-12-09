package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.port.SubtaskRepository.Progress;
import java.util.List;

/**
 * Every ticket on one board, for supervisors and the manager: the Queue first, then the agents' four columns.
 * {@code filter} is what's shown; {@code teams}, {@code agents} and {@code clients} fill the filter choices.
 * {@code leadsATeam}: the viewer leads at least one team, so "My teams" is offered.
 */
public record TeamBoard(List<Lane> lanes, Filter filter, List<Team> teams, boolean leadsATeam,
        List<Agent> agents, List<Client> clients) {

    public int shown() {
        return lanes.stream().mapToInt(lane -> lane.cards().size()).sum();
    }

    /** {@code key} is "QUEUE" or a ticket status. */
    public record Lane(String key, String title, List<Card> cards) {}

    /**
     * A ticket and who has it. {@code agent} and {@code teamName} are null while it waits in the Queue, and
     * {@code teamName} (their teams' names) is null for an agent in no team. {@code overdue}: it has waited long
     * enough to be escalated to the manager. {@code agentAway}: its agent is on leave right now.
     */
    public record Card(Ticket ticket, String clientName, Agent agent, String teamName, Progress progress, long notes,
            boolean handoverPending, boolean overdue, boolean agentAway) {}

    /**
     * What to show. {@code team}: "all", "mine" (the teams the viewer leads), "none" (agents in no team) or a team ID.
     * {@code agent} and {@code client}: an ID, or null for all.
     */
    public record Filter(String team, String agent, String client) {

        public static final String ALL = "all";
        public static final String NO_TEAM = "none";
        public static final String MINE = "mine";
    }
}
