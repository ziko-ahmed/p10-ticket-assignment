package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.Priority;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketStatus;
import io.prosperr.assignment.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** For the main app: read a ticket's status, or report that it changed. */
@RestController
@RequestMapping("/tickets")
public class TicketController {

    private final TicketService tickets;

    public TicketController(TicketService tickets) {
        this.tickets = tickets;
    }

    @GetMapping("/{ticketId}")
    public TicketResponse get(@PathVariable String ticketId) {
        return TicketResponse.from(tickets.get(ticketId));
    }

    @PatchMapping("/{ticketId}")
    public TicketResponse change(@PathVariable String ticketId, @Valid @RequestBody ChangeTicketStatusRequest body) {
        if (body.status() == null && body.priority() == null) {
            throw new InvalidRequestException("Send a status, a priority, or both");
        }
        Ticket ticket = tickets.get(ticketId);
        if (body.priority() != null) {
            ticket = tickets.changePriority(ticketId, WireNames.parse(Priority.class, body.priority(), "priority"));
        }
        if (body.status() != null) {
            ticket = tickets.changeStatus(ticketId, WireNames.parse(TicketStatus.class, body.status(), "status"));
        }
        return TicketResponse.from(ticket);
    }
}
