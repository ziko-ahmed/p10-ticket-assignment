package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.Ticket;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/** One line of the assignment log, ready to show. */
public record AssignmentRow(
        String time,
        String ticketId,
        String subject,
        String customer,
        String client,
        String ticketType,
        String agent,
        String reason,
        boolean assigned,
        String status) {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    static AssignmentRow of(
            Assignment assignment, Map<String, String> clientNames, Map<String, Ticket> tickets, ZoneId zone) {
        boolean assigned = assignment.agentId() != null;
        Ticket ticket = tickets.get(assignment.ticketId());
        return new AssignmentRow(
                TIME.format(assignment.createdAt().atZone(zone)),
                assignment.ticketId(),
                ticket == null ? null : ticket.subject(),
                ticket == null ? null : ticket.customer(),
                clientNames.getOrDefault(assignment.clientId(), assignment.clientId()),
                assignment.ticketType(),
                assigned ? assignment.agentName() : "Nobody",
                assignment.reason(),
                assigned,
                status(assignment, ticket));
    }

    /** The ticket's status now, on its current owner's row. An earlier owner's row says it moved on. */
    private static String status(Assignment assignment, Ticket ticket) {
        return switch (assignment.status()) {
            case MOVED -> "Moved on";
            case NO_AGENT -> null;
            case ASSIGNED -> ticket == null ? null : ticket.status().label();
        };
    }
}
