package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.DateRange;
import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.LeaveSource;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.LeaveRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class LeaveService {

    private final LeaveRepository leaves;
    private final AgentRepository agents;
    private final TicketMoves moves;
    private final Clock clock;

    public LeaveService(LeaveRepository leaves, AgentRepository agents, TicketMoves moves, Clock clock) {
        this.leaves = leaves;
        this.agents = agents;
        this.moves = moves;
        this.clock = clock;
    }

    public Leave mark(String agentId, LocalDate start, LocalDate end) {
        return markAndMove(agentId, start, end, DayPart.FULL).leave();
    }

    public Leave mark(String agentId, LocalDate start, LocalDate end, DayPart part) {
        return markAndMove(agentId, start, end, part).leave();
    }

    public MarkedLeave markAndMove(String agentId, LocalDate start, LocalDate end) {
        return markAndMove(agentId, start, end, DayPart.FULL);
    }

    /**
     * Leave the agent is on right now moves their not-started tickets straight away (TicketMoves). An afternoon off
     * booked in the morning moves them at midday, with the hourly check.
     */
    public MarkedLeave markAndMove(String agentId, LocalDate start, LocalDate end, DayPart part) {
        DateRange dates = new DateRange(start, Objects.requireNonNullElse(end, start));
        DayPart dayPart = Objects.requireNonNullElse(part, DayPart.FULL);
        if (dayPart != DayPart.FULL && !dates.start().equals(dates.end())) {
            throw new InvalidRequestException("A half day is a single date: leave the end date empty");
        }
        requireAgent(agentId);
        if (dates.end().isBefore(LocalDate.now(clock))) {
            throw new InvalidRequestException("Leave can't be entirely in the past");
        }
        Optional<Leave> clash = leaves.upcoming(agentId, dates.start()).stream()
                .filter(existing -> existing.dates().overlaps(dates))
                .findFirst();
        if (clash.isPresent()) {
            throw new InvalidRequestException(
                    "Overlaps existing leave " + clash.get().label(),
                    Map.of("leave_id", clash.get().id()));
        }
        Leave leave = leaves.add(agentId, dates, dayPart, LeaveSource.MANUAL, Instant.now(clock));
        TicketMoves.Moved moved = dates.contains(LocalDate.now(clock))
                ? moves.moveFor(agentId)
                : new TicketMoves.Moved(0, 0);
        return new MarkedLeave(leave, moved.toAgents(), moved.toQueue());
    }

    /**
     * Changes the dates of leave that isn't over. Leave already going keeps its first day, so past days stay true.
     */
    public MarkedLeave change(long leaveId, LocalDate start, LocalDate end, DayPart part) {
        return change(leaves.get(leaveId).orElseThrow(() -> NotFoundException.of("Leave", leaveId)),
                start, end, part);
    }

    /** The same, for an agent changing their own leave. */
    public MarkedLeave changeOwn(String agentId, long leaveId, LocalDate start, LocalDate end, DayPart part) {
        return change(leaves.get(leaveId)
                .filter(leave -> leave.agentId().equals(agentId))
                .orElseThrow(() -> NotFoundException.of("Leave", leaveId)), start, end, part);
    }

    private MarkedLeave change(Leave leave, LocalDate start, LocalDate end, DayPart part) {
        LocalDate today = LocalDate.now(clock);
        if (leave.dates().end().isBefore(today)) {
            throw new InvalidRequestException("This leave is already over");
        }
        DateRange dates = new DateRange(start, Objects.requireNonNullElse(end, start));
        DayPart dayPart = Objects.requireNonNullElse(part, DayPart.FULL);
        if (dayPart != DayPart.FULL && !dates.start().equals(dates.end())) {
            throw new InvalidRequestException("A half day is a single date: leave the end date empty");
        }
        if (leave.dates().start().isBefore(today) && !dates.start().equals(leave.dates().start())) {
            throw new InvalidRequestException("This leave has started, so its first day can't change");
        }
        if (dates.end().isBefore(today)) {
            throw new InvalidRequestException("Leave can't be entirely in the past");
        }
        Optional<Leave> clash = leaves.upcoming(leave.agentId(), dates.start()).stream()
                .filter(other -> other.id() != leave.id() && other.dates().overlaps(dates))
                .findFirst();
        if (clash.isPresent()) {
            throw new InvalidRequestException(
                    "Overlaps existing leave " + clash.get().label(),
                    Map.of("leave_id", clash.get().id()));
        }
        leaves.change(leave.id(), dates, dayPart);
        if (leave.dates().contains(today) && !dates.contains(today)) {
            agents.markBack(leave.agentId(), Instant.now(clock));
        }
        TicketMoves.Moved moved = dates.contains(today)
                ? moves.moveFor(leave.agentId())
                : new TicketMoves.Moved(0, 0);
        Leave changed = new Leave(leave.id(), leave.agentId(), dates, leave.source(), dayPart);
        return new MarkedLeave(changed, moved.toAgents(), moved.toQueue());
    }

    /** Ends leave now: leave that hasn't started is cancelled, ongoing leave ends yesterday. */
    public void end(long leaveId) {
        end(leaves.get(leaveId).orElseThrow(() -> NotFoundException.of("Leave", leaveId)));
    }

    /** The same, for an agent ending their own leave: someone else's leave is treated as not found. */
    public void endOwn(String agentId, long leaveId) {
        end(leaves.get(leaveId)
                .filter(leave -> leave.agentId().equals(agentId))
                .orElseThrow(() -> NotFoundException.of("Leave", leaveId)));
    }

    private void end(Leave leave) {
        long leaveId = leave.id();
        LocalDate today = LocalDate.now(clock);
        if (leave.dates().end().isBefore(today)) {
            throw new InvalidRequestException("This leave is already over");
        }
        if (leave.dates().contains(today)) {
            agents.markBack(leave.agentId(), Instant.now(clock));
        }
        if (leave.dates().start().isBefore(today)) {
            leaves.shorten(leaveId, today.minusDays(1));
        } else {
            leaves.cancel(leaveId, Instant.now(clock));
        }
    }

    @Transactional(readOnly = true)
    public List<Leave> upcoming(String agentId) {
        requireAgent(agentId);
        return leaves.upcoming(agentId, LocalDate.now(clock));
    }

    private void requireAgent(String agentId) {
        if (agents.get(agentId).isEmpty()) {
            throw NotFoundException.of("Agent", agentId);
        }
    }
}
