package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.Leave;
import java.time.LocalDate;

public record LeaveResponse(
        long id, String agentId, LocalDate startDate, LocalDate endDate, String part, String source) {

    static LeaveResponse from(Leave leave) {
        return new LeaveResponse(
                leave.id(), leave.agentId(), leave.dates().start(), leave.dates().end(),
                WireNames.of(leave.part()), WireNames.of(leave.source()));
    }
}
