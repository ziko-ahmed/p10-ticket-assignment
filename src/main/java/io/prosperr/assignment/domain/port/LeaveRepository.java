package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.DateRange;
import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.LeaveSource;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LeaveRepository {

    Leave add(String agentId, DateRange dates, DayPart part, LeaveSource source, Instant at);

    Optional<Leave> get(long leaveId);

    void cancel(long leaveId, Instant at);

    void shorten(long leaveId, LocalDate newEnd);

    void change(long leaveId, DateRange dates, DayPart part);

    List<Leave> upcoming(String agentId, LocalDate fromDay);

    List<Leave> onDay(Collection<String> agentIds, LocalDate day);
}
