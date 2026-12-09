package io.prosperr.assignment.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record UpdateTicketTypeRequest(
        @Size(min = 1, max = 100) String name,
        @Min(1) @Max(10) Integer weight,
        Boolean active) {}
