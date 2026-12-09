package io.prosperr.assignment.domain;

import java.time.Instant;

/**
 * A ticket and where it is now. Its assignments (who got it and why) live in the log.
 * {@code agentId} is null while it waits in the Queue. {@code subject}, {@code customer} and {@code description}
 * are optional; {@code priority} is normal unless the main app says otherwise.
 */
public record Ticket(
        String id,
        String clientId,
        String ticketType,
        String subject,
        String customer,
        String description,
        Priority priority,
        String agentId,
        TicketStatus status,
        Instant assignedAt,
        Instant updatedAt) {

    public Ticket {
        priority = priority == null ? Priority.NORMAL : priority;
    }

    public Ticket(String id, String clientId, String ticketType, String subject, String customer, String agentId,
            TicketStatus status, Instant assignedAt, Instant updatedAt) {
        this(id, clientId, ticketType, subject, customer, null, Priority.NORMAL, agentId, status, assignedAt,
                updatedAt);
    }

    public static Ticket assigned(Assignment assignment, About about) {
        return new Ticket(assignment.ticketId(), assignment.clientId(), assignment.ticketType(), about.subject(),
                about.customer(), about.description(), about.priority(), assignment.agentId(), TicketStatus.ASSIGNED,
                assignment.createdAt(), assignment.createdAt());
    }

    /** A new ticket that nobody could take. */
    public static Ticket queued(String id, String clientId, String ticketType, About about, Instant at) {
        return new Ticket(id, clientId, ticketType, about.subject(), about.customer(), about.description(),
                about.priority(), null, TicketStatus.IN_QUEUE, at, at);
    }

    /** What a ticket is about, as the main app sent it. Every part is optional. */
    public record About(String subject, String customer, String description, Priority priority) {

        public static final About NOTHING = new About(null, null, null, null);
    }

    public Ticket moveTo(TicketStatus next, Instant at) {
        if (!status.next().contains(next)) {
            throw new InvalidRequestException(
                    "A ticket can't go from " + status.label() + " to " + next.label());
        }
        return with(agentId, next, assignedAt, at);
    }

    /** A new owner starts from scratch: the ticket is not started for them. */
    public Ticket ownedBy(String newAgentId, Instant at) {
        return with(newAgentId, TicketStatus.ASSIGNED, at, at);
    }

    public Ticket toQueue(Instant at) {
        return with(null, TicketStatus.IN_QUEUE, assignedAt, at);
    }

    public Ticket withPriority(Priority next, Instant at) {
        return new Ticket(id, clientId, ticketType, subject, customer, description, next, agentId, status, assignedAt,
                at);
    }

    private Ticket with(String owner, TicketStatus next, Instant assigned, Instant at) {
        return new Ticket(id, clientId, ticketType, subject, customer, description, priority, owner, next, assigned,
                at);
    }

    /** What to call it on screen: the subject when there is one. */
    public String title() {
        return subject == null || subject.isBlank() ? id : subject;
    }
}
