package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface TicketRepository {

    void add(Ticket ticket);

    Optional<Ticket> get(String ticketId);

    /** The agent's tickets that are still open, plus the ones they finished since {@code since}. */
    List<Ticket> forAgent(String agentId, Instant since);

    void update(Ticket ticket);

    Map<String, TicketStatus> statuses(Collection<String> ticketIds);

    /** Every ticket still open (the Queue included), plus the ones finished since {@code since}. */
    List<Ticket> current(Instant since);

    /** Tickets waiting in the Queue, oldest first. */
    List<Ticket> inQueue();

    long count();

    /** Open tickets owned by these agents, oldest first. */
    List<Ticket> openFor(Collection<String> agentIds);

    /** The agents who own at least one not-started ticket. */
    List<String> agentsWithNotStarted();
}
