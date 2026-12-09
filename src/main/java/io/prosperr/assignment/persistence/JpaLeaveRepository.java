package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.DateRange;
import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.LeaveSource;
import io.prosperr.assignment.domain.port.LeaveRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaLeaveRepository implements LeaveRepository {

    private final LeaveJpa leaves;

    JpaLeaveRepository(LeaveJpa leaves) {
        this.leaves = leaves;
    }

    @Override
    public Leave add(String agentId, DateRange dates, DayPart part, LeaveSource source, Instant at) {
        return leaves.save(new LeaveEntity(agentId, dates, part, source, at)).toDomain();
    }

    @Override
    public Optional<Leave> get(long leaveId) {
        return leaves.findByIdAndCancelledAtIsNull(leaveId).map(LeaveEntity::toDomain);
    }

    @Override
    public void cancel(long leaveId, Instant at) {
        leaves.findById(leaveId).ifPresent(row -> row.cancel(at));
    }

    @Override
    public void shorten(long leaveId, LocalDate newEnd) {
        leaves.findById(leaveId).ifPresent(row -> row.endOn(newEnd));
    }

    @Override
    public void change(long leaveId, DateRange dates, DayPart part) {
        leaves.findById(leaveId).ifPresent(row -> row.change(dates, part));
    }

    @Override
    public List<Leave> upcoming(String agentId, LocalDate fromDay) {
        return leaves.upcoming(agentId, fromDay).stream().map(LeaveEntity::toDomain).toList();
    }

    @Override
    public List<Leave> onDay(Collection<String> agentIds, LocalDate day) {
        if (agentIds.isEmpty()) {
            return List.of();
        }
        return leaves.onDay(agentIds, day).stream().map(LeaveEntity::toDomain).toList();
    }
}
