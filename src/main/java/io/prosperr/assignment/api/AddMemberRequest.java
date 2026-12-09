package io.prosperr.assignment.api;

import jakarta.validation.constraints.NotBlank;

public record AddMemberRequest(@NotBlank String agentId) {}
