package io.prosperr.assignment.domain;

/**
 * The hierarchy. The manager sets the rules and logins and gets escalations. Supervisors lead a team of agents,
 * see everything and run the day. Agents see their own work. (ADMIN is stored for the manager.)
 */
public enum Role {
    ADMIN,
    SUPERVISOR,
    AGENT;

    public String label() {
        return switch (this) {
            case ADMIN -> "Manager";
            case SUPERVISOR -> "Supervisor";
            case AGENT -> "Agent";
        };
    }
}
