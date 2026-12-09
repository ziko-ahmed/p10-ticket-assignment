package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketStatus;
import io.prosperr.assignment.domain.port.TicketRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
public class JpaTicketRepository implements TicketRepository {

    private static final List<TicketStatus> DONE = List.of(TicketStatus.RESOLVED, TicketStatus.CLOSED);

    private final TicketJpa tickets;

    JpaTicketRepository(TicketJpa tickets) {
        this.tickets = tickets;
    }

    @Override
    public void add(Ticket ticket) {
        tickets.save(new TicketEntity(ticket));
    }

    @Override
    public Optional<Ticket> get(String ticketId) {
        return tickets.findById(ticketId).map(TicketEntity::toDomain);
    }

    @Override
    public List<Ticket> forAgent(String agentId, Instant since) {
        return tickets.forAgent(agentId, DONE, since).stream().map(TicketEntity::toDomain).toList();
    }

    @Override
    public List<Ticket> current(Instant since) {
        return tickets.current(DONE, since).stream().map(TicketEntity::toDomain).toList();
    }

    @Override
    public void update(Ticket ticket) {
        tickets.findById(ticket.id()).ifPresent(row -> row.update(ticket));
    }

    @Override
    public Map<String, TicketStatus> statuses(Collection<String> ticketIds) {
        if (ticketIds.isEmpty()) {
            return Map.of();
        }
        return tickets.findByIdIn(ticketIds).stream()
                .collect(Collectors.toMap(TicketEntity::id, TicketEntity::status));
    }

    @Override
    public List<Ticket> inQueue() {
        return tickets.findByStatusOrderByUpdatedAtAsc(TicketStatus.IN_QUEUE).stream()
                .map(TicketEntity::toDomain)
                .toList();
    }

    @Override
    public long count() {
        return tickets.count();
    }

    @Override
    public List<Ticket> openFor(Collection<String> agentIds) {
        if (agentIds.isEmpty()) {
            return List.of();
        }
        return tickets.openFor(agentIds, DONE).stream().map(TicketEntity::toDomain).toList();
    }

    @Override
    public List<String> agentsWithNotStarted() {
        return tickets.agentsWithStatus(TicketStatus.ASSIGNED);
    }
}
