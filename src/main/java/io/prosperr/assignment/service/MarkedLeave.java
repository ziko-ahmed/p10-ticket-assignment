package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Leave;

/** New or changed leave, and where the agent's not-started tickets went because of it (nothing unless it covers today). */
public record MarkedLeave(Leave leave, int toAgents, int toQueue) {

    /** For the page's message: empty when nothing moved. */
    public String movedNote() {
        return new TicketMoves.Moved(toAgents, toQueue).note();
    }
}
