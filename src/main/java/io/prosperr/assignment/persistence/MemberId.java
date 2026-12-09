package io.prosperr.assignment.persistence;

import java.io.Serializable;
import java.util.Objects;

class MemberId implements Serializable {

    private static final long serialVersionUID = 1L;

    private String clientId;
    private String agentId;

    protected MemberId() {}

    MemberId(String clientId, String agentId) {
        this.clientId = clientId;
        this.agentId = agentId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof MemberId that
                && clientId.equals(that.clientId)
                && agentId.equals(that.agentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(clientId, agentId);
    }
}
