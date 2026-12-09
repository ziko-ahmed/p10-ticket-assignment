package io.prosperr.assignment.api;

import jakarta.validation.constraints.NotBlank;

public record ChangeStrategyRequest(@NotBlank String strategy) {}
