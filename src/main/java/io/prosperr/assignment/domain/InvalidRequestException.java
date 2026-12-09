package io.prosperr.assignment.domain;

import java.util.Map;

public final class InvalidRequestException extends DomainException {

    public InvalidRequestException(String message) {
        this(message, Map.of());
    }

    public InvalidRequestException(String message, Map<String, Object> details) {
        super("INVALID_REQUEST", message, details);
    }
}
