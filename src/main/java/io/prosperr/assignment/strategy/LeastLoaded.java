package io.prosperr.assignment.strategy;

import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.TimeWindow;
import io.prosperr.assignment.domain.port.AssignmentHistory;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/**
 * Least work assigned today across all clients. Ties go to whoever has waited longest.
 *
 * <p>Someone who started partway through the day (back from a morning off, newly added) doesn't start at zero, or
 * they'd get every ticket until they caught up. They're counted as level with the least busy colleague who was
 * already there when they arrived.
 */
public final class LeastLoaded implements AssignmentStrategy {

    private final Clock clock;

    public LeastLoaded(Clock clock) {
        this.clock = clock;
    }

    @Override
    public StrategyName name() {
        return StrategyName.LEAST_LOADED;
    }

    @Override
    public Pick pick(Client client, List<Member> candidates, AssignmentHistory history) {
        List<String> agentIds = candidates.stream().map(member -> member.agent().id()).toList();
        TimeWindow today = TimeWindow.ofDay(LocalDate.now(clock), clock.getZone());
        Map<String, Integer> work = history.workBetween(agentIds, today);
        Map<String, Long> lastIds = history.lastAssignmentIds(agentIds);

        Map<String, Integer> headStart = headStarts(agentIds, today, history);

        ToIntFunction<Member> workOf = member -> work.getOrDefault(member.agent().id(), 0)
                + headStart.getOrDefault(member.agent().id(), 0);
        List<Member> ranked = candidates.stream()
                .sorted(Comparator.comparingInt(workOf)
                        .thenComparingLong(member -> lastIds.getOrDefault(member.agent().id(), 0L))
                        .thenComparingInt(Member::position))
                .toList();

        Member chosen = ranked.getFirst();
        String loads = ranked.stream()
                .map(member -> {
                    int added = headStart.getOrDefault(member.agent().id(), 0);
                    String shown = member.agent().name() + " " + workOf.applyAsInt(member);
                    return added == 0 ? shown : shown + " [" + added + " added for starting late]";
                })
                .collect(Collectors.joining(", "));
        String reason = "least_loaded: least work today across all clients (" + loads + ")";
        if (ranked.size() > 1 && workOf.applyAsInt(ranked.get(1)) == workOf.applyAsInt(chosen)) {
            reason += "; tie went to whoever waited longest since their last ticket";
        }
        return new Pick(chosen, reason);
    }

    /** What to add to each late starter's count. Handled in order of arrival, so later ones see earlier ones. */
    private static Map<String, Integer> headStarts(
            List<String> agentIds, TimeWindow today, AssignmentHistory history) {
        Map<String, Instant> from = history.availableFrom(agentIds);
        Map<String, Integer> added = new HashMap<>();
        from.entrySet().stream().sorted(Map.Entry.comparingByValue()).forEach(late -> {
            Instant arrived = late.getValue();
            Map<String, Integer> before = history.workBetween(agentIds, new TimeWindow(today.start(), arrived));
            agentIds.stream()
                    .filter(id -> !from.containsKey(id) || from.get(id).isBefore(arrived))
                    .mapToInt(id -> before.getOrDefault(id, 0) + added.getOrDefault(id, 0))
                    .min()
                    .ifPresent(level -> {
                        int behind = level - before.getOrDefault(late.getKey(), 0);
                        if (behind > 0) {
                            added.put(late.getKey(), behind);
                        }
                    });
        });
        return added;
    }
}
