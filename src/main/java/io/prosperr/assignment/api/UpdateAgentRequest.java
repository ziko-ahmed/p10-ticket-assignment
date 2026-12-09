package io.prosperr.assignment.api;

import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateAgentRequest(
        @Size(min = 1, max = 100) String name,
        @Size(max = 200) String email,
        Boolean active,
        List<String> ticketTypes) {}
