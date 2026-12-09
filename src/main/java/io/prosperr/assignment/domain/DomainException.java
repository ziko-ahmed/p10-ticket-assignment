package io.prosperr.assignment.domain;

import java.util.Map;

public abstract sealed class DomainException extends RuntimeException
        permits NotFoundException,
                AlreadyExistsException,
                InvalidRequestException,
                NoAvailableAgentException {

    private final String code;
    private final Map<String, Object> details;

    protected DomainException(String code, String message, Map<String, Object> details) {
        super(message);
        this.code = code;
        this.details = Map.copyOf(details);
    }

    public String code() {
        return code;
    }

    public Map<String, Object> details() {
        return details;
    }
}
