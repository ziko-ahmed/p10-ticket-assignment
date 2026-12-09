package io.prosperr.assignment.domain;

import java.util.Map;

public final class AlreadyExistsException extends DomainException {

    public AlreadyExistsException(String message) {
        super("ALREADY_EXISTS", message, Map.of());
    }
}
