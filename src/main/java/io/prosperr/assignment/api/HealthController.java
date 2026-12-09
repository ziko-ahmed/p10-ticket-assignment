package io.prosperr.assignment.api;

import io.prosperr.assignment.service.TicketTypeService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * For monitoring and the host: is the service up and can it reach its database. Needs no key and tells nothing else.
 */
@RestController
public class HealthController {

    private final TicketTypeService ticketTypes;

    public HealthController(TicketTypeService ticketTypes) {
        this.ticketTypes = ticketTypes;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        try {
            ticketTypes.listAll();
            return ResponseEntity.ok(Map.of("status", "up"));
        } catch (RuntimeException unreachable) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("status", "down"));
        }
    }
}
