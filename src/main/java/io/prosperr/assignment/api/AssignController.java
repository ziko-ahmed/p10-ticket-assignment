package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.NoAvailableAgentException;
import io.prosperr.assignment.domain.Priority;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketType;
import io.prosperr.assignment.service.AssignmentService;
import io.prosperr.assignment.service.TicketRequest;
import jakarta.validation.Valid;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AssignController {

    private final AssignmentService assignments;

    public AssignController(AssignmentService assignments) {
        this.assignments = assignments;
    }

    /** 200 with the agent, or 202 when nobody is available and the ticket waits in the Queue. */
    @PostMapping("/assign")
    public ResponseEntity<Object> assign(@Valid @RequestBody AssignRequest body) {
        String ticketType = Objects.requireNonNullElse(body.ticketType(), TicketType.DEFAULT_CODE);
        Priority priority = body.priority() == null
                ? null
                : WireNames.parse(Priority.class, body.priority(), "priority");
        TicketRequest request = new TicketRequest(body.clientId(), body.ticketId(), ticketType,
                new Ticket.About(body.subject(), body.customer(), body.description(), priority));
        try {
            return ResponseEntity.ok(AssignmentResponse.from(assignments.assign(request)));
        } catch (NoAvailableAgentException e) {
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(QueuedResponse.from(e));
        }
    }
}
