package io.prosperr.assignment.domain;

/** A person who signs in to the web UI. An agent login is linked to its agent. The main app uses an API key instead. */
public record UserAccount(long id, String email, String name, Role role, String agentId, boolean active) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isAgent() {
        return role == Role.AGENT;
    }

    public boolean isSupervisor() {
        return role == Role.SUPERVISOR;
    }

    /** The manager and supervisors: they see everything and run the Queue. */
    public boolean isStaff() {
        return role == Role.ADMIN || role == Role.SUPERVISOR;
    }
}
