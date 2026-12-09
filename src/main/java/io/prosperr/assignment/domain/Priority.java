package io.prosperr.assignment.domain;

/**
 * How urgent a ticket is. The main app sends it, and the ticket's agent or a supervisor can change it later.
 * It only orders the agent's board: it never changes who gets a ticket.
 */
public enum Priority {
    URGENT("Urgent"),
    HIGH("High"),
    NORMAL("Normal"),
    LOW("Low");

    private final String label;

    Priority(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
