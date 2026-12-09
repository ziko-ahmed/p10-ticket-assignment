package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketStatus;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.TicketRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Not-started tickets don't wait for someone on leave: they move with the client's method, or to the Queue.
 * Started tickets stay; the agent finishes them or asks their supervisor for a hand-over. Safe to run any number of
 * times.
 */
@Service
public class TicketMoves {

    private final TicketRepository tickets;
    private final AwayNow away;
    private final AgentRepository agents;
    private final AssignmentService assignments;
    private final Clock clock;

    public TicketMoves(
            TicketRepository tickets,
            AwayNow away,
            AgentRepository agents,
            AssignmentService assignments,
            Clock clock) {
        this.tickets = tickets;
        this.away = away;
        this.agents = agents;
        this.assignments = assignments;
        this.clock = clock;
    }

    /** How many tickets went to another agent, and how many to the supervisor queue. */
    public record Moved(int toAgents, int toQueue) {

        static final Moved NONE = new Moved(0, 0);

        Moved plus(Moved other) {
            return new Moved(toAgents + other.toAgents, toQueue + other.toQueue);
        }

        public int total() {
            return toAgents + toQueue;
        }

        /** What to add to a success message, empty when nothing moved. */
        public String note() {
            List<String> parts = new ArrayList<>();
            if (toAgents > 0) {
                parts.add(count(toAgents) + " moved to someone else");
            }
            if (toQueue > 0) {
                parts.add(count(toQueue) + " went to the Queue (nobody else is in)");
            }
            return parts.isEmpty() ? "" : ". Not-started tickets: " + String.join(", ", parts);
        }

        private static String count(int tickets) {
            return tickets == 1 ? "1 ticket" : tickets + " tickets";
        }
    }

    /** For everyone away right now (a half day counts for its half). Returns how many tickets moved. */
    public int moveOffAgentsOnLeave() {
        List<String> owners = tickets.agentsWithNotStarted();
        if (owners.isEmpty()) {
            return 0;
        }
        return away.of(owners).stream()
                .map(this::moveOff)
                .reduce(Moved.NONE, Moved::plus)
                .total();
    }

    /** For one agent, if they're away right now. */
    public Moved moveFor(String agentId) {
        return away.of(List.of(agentId)).stream()
                .map(this::moveOff)
                .reduce(Moved.NONE, Moved::plus);
    }

    /**
     * For someone who has stopped taking tickets (deactivated, or removed from a client). {@code clientId} null means
     * every client. Started tickets stay.
     */
    public Moved moveNotStarted(String agentId, String clientId, String why) {
        int toAgents = 0;
        int toQueue = 0;
        for (Ticket ticket : tickets.openFor(List.of(agentId))) {
            if (ticket.status() != TicketStatus.ASSIGNED
                    || clientId != null && !clientId.equals(ticket.clientId())) {
                continue;
            }
            if (assignments.moveNotStarted(ticket.id(), agentId, why).isPresent()) {
                toAgents++;
            } else if (tickets.get(ticket.id()).map(Ticket::agentId).isEmpty()) {
                toQueue++;
            }
        }
        return new Moved(toAgents, toQueue);
    }

    private Moved moveOff(Leave leave) {
        String name = agents.get(leave.agentId()).map(Agent::name).orElse(leave.agentId());
        String why = "re-assigned: " + name + " on leave " + leave.label();
        return moveNotStarted(leave.agentId(), null, why);
    }
}
