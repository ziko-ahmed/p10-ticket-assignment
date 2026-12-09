package io.prosperr.assignment.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateClientRequest(
        @NotNull @Pattern(regexp = Patterns.SLUG) String id,
        @NotBlank @Size(max = 100) String name,
        String strategy) {}
