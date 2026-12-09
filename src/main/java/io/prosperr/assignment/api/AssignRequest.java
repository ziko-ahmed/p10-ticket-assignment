package io.prosperr.assignment.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssignRequest(
        @NotBlank String clientId,
        @NotBlank @Size(max = 100) String ticketId,
        String ticketType,
        @Size(max = 200) String subject,
        @Size(max = 100) String customer,
        @Size(max = 4000) String description,
        String priority) {}
