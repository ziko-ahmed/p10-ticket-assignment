package io.prosperr.assignment.domain;

import java.util.Map;

public final class NoAvailableAgentException extends DomainException {

    public NoAvailableAgentException(String message, Map<String, Object> details) {
        super("NO_AVAILABLE_AGENT", message, details);
    }
}
