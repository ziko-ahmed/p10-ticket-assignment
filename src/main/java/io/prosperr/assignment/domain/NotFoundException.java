package io.prosperr.assignment.domain;

import java.util.Map;

public final class NotFoundException extends DomainException {

    public NotFoundException(String message) {
        super("NOT_FOUND", message, Map.of());
    }

    public static NotFoundException of(String thing, Object id) {
        return new NotFoundException(thing + " '" + id + "' not found");
    }
}
