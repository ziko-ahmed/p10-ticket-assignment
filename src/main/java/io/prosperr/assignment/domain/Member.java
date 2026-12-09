package io.prosperr.assignment.domain;

public record Member(String clientId, Agent agent, int position, boolean active) {

    public Member(String clientId, Agent agent, int position) {
        this(clientId, agent, position, true);
    }
}
