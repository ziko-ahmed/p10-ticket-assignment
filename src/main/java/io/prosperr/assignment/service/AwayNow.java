package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.LeaveRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Who is away right now. Whole-day leave counts all day; a morning off counts before midday, an afternoon off from
 * midday ({@code assignment.midday}, 1 pm by default). Everything that picks or moves tickets asks this.
 */
@Service
@Transactional(readOnly = true)
public class AwayNow {

    private final LeaveRepository leaves;
    private final AgentRepository agents;
    private final Clock clock;
    private final LocalTime midday;

    public AwayNow(
            LeaveRepository leaves,
            AgentRepository agents,
            Clock clock,
            @Value("${assignment.midday:13:00}") String midday) {
        this.leaves = leaves;
        this.agents = agents;
        this.clock = clock;
        this.midday = LocalTime.parse(midday);
    }

    /** The leave each of these agents is on at this moment. */
    public List<Leave> of(Collection<String> agentIds) {
        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);
        return leaves.onDay(agentIds, today).stream()
                .filter(leave -> leave.awayAt(today, now, midday))
                .toList();
    }

    public Optional<Leave> of(String agentId) {
        return of(List.of(agentId)).stream().findFirst();
    }

    /**
     * Who started taking tickets partway through today, and when: back from a morning off (midday), or added,
     * reactivated or back from leave that was ended early.
     */
    public Map<String, Instant> startedToday(Collection<String> agentIds) {
        LocalDate today = LocalDate.now(clock);
        Instant startOfDay = today.atStartOfDay(clock.getZone()).toInstant();
        Map<String, Instant> started = new HashMap<>(agents.startedAt(agentIds));
        started.values().removeIf(at -> at.isBefore(startOfDay));
        if (!LocalTime.now(clock).isBefore(midday)) {
            Instant noon = today.atTime(midday).atZone(clock.getZone()).toInstant();
            leaves.onDay(agentIds, today).stream()
                    .filter(leave -> leave.part() == DayPart.MORNING)
                    .forEach(leave -> started.merge(leave.agentId(), noon, (a, b) -> a.isAfter(b) ? a : b));
        }
        return started;
    }

    public LocalTime midday() {
        return midday;
    }
}
