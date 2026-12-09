package io.prosperr.assignment.domain;

/** A deactivated client keeps its history and takes no new tickets. */
public record Client(String id, String name, StrategyName strategy, boolean active) {

    public Client(String id, String name, StrategyName strategy) {
        this(id, name, strategy, true);
    }

    public Client withStrategy(StrategyName newStrategy) {
        return new Client(id, name, newStrategy, active);
    }
}
