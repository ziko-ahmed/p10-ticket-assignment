package io.prosperr.assignment.api;

import io.prosperr.assignment.service.ClientView;
import java.util.List;

public record ClientResponse(String id, String name, String strategy, boolean active, List<MemberResponse> members) {

    public record MemberResponse(String agentId, String agentName, int position) {}

    static ClientResponse from(ClientView view) {
        return new ClientResponse(
                view.client().id(),
                view.client().name(),
                WireNames.of(view.client().strategy()),
                view.client().active(),
                view.members().stream()
                        .map(m -> new MemberResponse(m.agent().id(), m.agent().name(), m.position()))
                        .toList());
    }
}
