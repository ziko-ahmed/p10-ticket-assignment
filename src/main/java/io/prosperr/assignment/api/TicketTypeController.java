package io.prosperr.assignment.api;

import io.prosperr.assignment.service.TicketTypeService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ticket-types")
public class TicketTypeController {

    private final TicketTypeService ticketTypes;

    public TicketTypeController(TicketTypeService ticketTypes) {
        this.ticketTypes = ticketTypes;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TicketTypeResponse create(@Valid @RequestBody CreateTicketTypeRequest body) {
        int weight = Objects.requireNonNullElse(body.weight(), 1);
        return TicketTypeResponse.from(ticketTypes.create(body.code(), body.name(), weight));
    }

    @GetMapping
    public List<TicketTypeResponse> list() {
        return ticketTypes.listAll().stream().map(TicketTypeResponse::from).toList();
    }

    /** Only for a type that was never used and that no agent has ticked. */
    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String code) {
        ticketTypes.delete(code);
    }

    @PatchMapping("/{code}")
    public TicketTypeResponse update(@PathVariable String code, @Valid @RequestBody UpdateTicketTypeRequest body) {
        return TicketTypeResponse.from(ticketTypes.update(code, body.name(), body.weight(), body.active()));
    }
}
