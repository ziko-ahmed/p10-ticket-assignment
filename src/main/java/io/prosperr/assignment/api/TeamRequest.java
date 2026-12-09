package io.prosperr.assignment.api;

import jakarta.validation.constraints.Size;
import java.util.List;

/** For create, {@code name} is required. For update, anything left out stays as it is. Empty lists mean "all". */
public record TeamRequest(
        @Size(min = 1, max = 100) String name,
        List<String> agentIds,
        List<Long> leadIds,
        List<Long> managerIds,
        List<String> ticketTypes,
        List<String> clientIds) {}
