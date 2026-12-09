package io.prosperr.assignment.domain;

public record TicketType(String code, String name, int weight, boolean active) {

    public static final String DEFAULT_CODE = "claim";

    public TicketType(String code, String name, int weight) {
        this(code, name, weight, true);
    }
}
