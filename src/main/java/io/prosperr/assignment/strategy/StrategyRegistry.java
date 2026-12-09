package io.prosperr.assignment.strategy;

import io.prosperr.assignment.domain.StrategyName;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class StrategyRegistry {

    private final Map<StrategyName, AssignmentStrategy> byName;

    public StrategyRegistry(List<AssignmentStrategy> strategies) {
        this.byName = strategies.stream()
                .collect(Collectors.toUnmodifiableMap(AssignmentStrategy::name, Function.identity()));
    }

    public AssignmentStrategy get(StrategyName name) {
        return Objects.requireNonNull(byName.get(name), () -> "No strategy registered for " + name);
    }
}
