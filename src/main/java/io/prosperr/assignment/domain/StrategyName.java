package io.prosperr.assignment.domain;

public enum StrategyName {
    ROUND_ROBIN,
    LEAST_LOADED;

    public String label() {
        return switch (this) {
            case ROUND_ROBIN -> "Round-robin";
            case LEAST_LOADED -> "Least loaded today";
        };
    }
}
