package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.QueueView.AgentLoad;
import io.prosperr.assignment.service.TodayView.ClientDay;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Everything on one page: is anything wrong, is every client covered, who has what, who is off this week.
 * {@code queue} carries who can take a ticket, for the re-assign pickers.
 */
public record DashboardView(
        LocalDate date,
        Headline headline,
        List<ClientDay> clients,
        List<Bar> load,
        LeaveWeek week,
        List<Team> teams,
        PerDay perDay,
        QueueView queue) {

    public record Headline(
            long ticketsToday, int waiting, int escalated, int handovers, int agentsIn, int agentsOff) {}

    /**
     * One agent's tickets today, across all clients; a moved ticket counts for its new owner. {@code percent} sizes
     * the bar against the busiest agent.
     */
    public record Bar(Agent agent, long tickets, int percent, boolean onLeave) {}

    /** The next seven days, and who is off on which of them. Only agents with leave that week are listed. */
    public record LeaveWeek(List<LocalDate> days, List<LeaveRow> rows) {}

    /** Per day: empty when they work, else how much of the day they're off. */
    public record LeaveRow(Agent agent, List<Optional<DayPart>> off) {}

    /** Tickets each agent was given on each of the last seven days, oldest first, today last. */
    public record PerDay(List<LocalDate> days, List<DayRow> rows) {}

    /** {@code total} is the week's sum. A moved ticket counts for its new owner, as least loaded counts it. */
    public record DayRow(Agent agent, List<Long> tickets, long total) {}

    /**
     * A team and its agents. {@code name} is null for agents in no team; {@code leads} names its supervisors. An
     * agent in several teams shows in each.
     */
    public record Team(String name, String leads, List<AgentLoad> agents) {

        public int openTickets() {
            return agents.stream().mapToInt(load -> load.tickets().size()).sum();
        }

        public long agentsIn() {
            return agents.stream().filter(load -> load.onLeave() == null && load.agent().active()).count();
        }
    }
}
