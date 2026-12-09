package io.prosperr.assignment.api;

import jakarta.validation.constraints.Size;

/** Send what changes; the rest stays. */
public record UpdateClientRequest(@Size(min = 1, max = 100) String name, String strategy, Boolean active) {}
