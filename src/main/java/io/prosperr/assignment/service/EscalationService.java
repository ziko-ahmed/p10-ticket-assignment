package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.HandoverRequest;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.port.ClientRepository;
import io.prosperr.assignment.domain.port.HandoverRepository;
import io.prosperr.assignment.domain.port.TicketRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Up the hierarchy: a ticket waiting in the Queue, or a hand-over request nobody has decided, goes to the manager
 * once it has waited longer than {@code assignment.escalate-after-minutes} (15 by default). Each wait escalates once.
 */
@Service
@Transactional
public class EscalationService {

    private final TicketRepository tickets;
    private final HandoverRepository handovers;
    private final ClientRepository clients;
    private final NotificationService notifications;
    private final Clock clock;
    private final Duration after;

    public EscalationService(
            TicketRepository tickets,
            HandoverRepository handovers,
            ClientRepository clients,
            NotificationService notifications,
            Clock clock,
            @Value("${assignment.escalate-after-minutes:15}") long minutes) {
        this.tickets = tickets;
        this.handovers = handovers;
        this.clients = clients;
        this.notifications = notifications;
        this.clock = clock;
        this.after = Duration.ofMinutes(minutes);
    }

    public Duration after() {
        return after;
    }

    /** "1 minute", "15 minutes". */
    public static String minutes(Duration duration) {
        long minutes = duration.toMinutes();
        return minutes == 1 ? "1 minute" : minutes + " minutes";
    }

    /** Whether something that started waiting at {@code since} has waited too long. */
    public boolean overdue(Instant since) {
        return !since.plus(after).isAfter(Instant.now(clock));
    }

    /** Returns how many were escalated now. Safe to run any number of times. */
    public int escalateOverdue() {
        int escalated = 0;
        for (Ticket ticket : tickets.inQueue()) {
            if (overdue(ticket.updatedAt()) && notifications.escalate(ticket.id(), ticket.clientId(),
                    ticket.ticketType(), membersOf(ticket.clientId()), ticket.updatedAt(),
                    "Escalated: " + ticket.id() + " for " + clientName(ticket.clientId()) + " has waited in the Queue"
                            + " over " + minutes(after))) {
                escalated++;
            }
        }
        for (HandoverRequest request : handovers.pending()) {
            if (overdue(request.createdAt()) && notifications.escalate(request.ticketId(), ticketOf(request),
                    List.of(request.agentId()), request.createdAt(),
                    "Escalated: nobody has decided the hand-over of " + request.ticketId() + " for over "
                            + minutes(after))) {
                escalated++;
            }
        }
        return escalated;
    }

    private Ticket ticketOf(HandoverRequest request) {
        return tickets.get(request.ticketId()).orElse(null);
    }

    private List<String> membersOf(String clientId) {
        return clients.members(clientId).stream().map(member -> member.agent().id()).toList();
    }

    private String clientName(String clientId) {
        return clients.get(clientId).map(Client::name).orElse(clientId);
    }
}
