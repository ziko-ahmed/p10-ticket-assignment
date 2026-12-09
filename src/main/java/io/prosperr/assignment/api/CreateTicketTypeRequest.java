package io.prosperr.assignment.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateTicketTypeRequest(
        @NotNull @Pattern(regexp = Patterns.SLUG) String code,
        @NotBlank @Size(max = 100) String name,
        @Min(1) @Max(10) Integer weight) {}
