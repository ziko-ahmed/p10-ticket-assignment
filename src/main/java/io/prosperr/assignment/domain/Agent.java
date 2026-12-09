package io.prosperr.assignment.domain;

import java.util.Set;

/**
 * {@code ticketTypes}: the types they take as a generalist; empty means every type. {@code specialties}: the types
 * their teams handle, which they get before generalists do. A specialty always counts as a type they take.
 */
public record Agent(
        String id, String name, String email, boolean active, Set<String> ticketTypes, Set<String> specialties) {

    public Agent {
        specialties = Set.copyOf(specialties);
        ticketTypes = Set.copyOf(ticketTypes);
    }

    public Agent(String id, String name, String email, boolean active, Set<String> ticketTypes) {
        this(id, name, email, active, ticketTypes, Set.of());
    }

    public Agent(String id, String name) {
        this(id, name, null, true, Set.of(), Set.of());
    }

    public boolean handles(String ticketType) {
        return ticketTypes.isEmpty() || ticketTypes.contains(ticketType) || specialties.contains(ticketType);
    }

    public boolean specialistIn(String ticketType) {
        return specialties.contains(ticketType);
    }

    /** Specialist (from a team), Handles or No, for one ticket type. */
    public Skill skill(String ticketType) {
        if (specialistIn(ticketType)) {
            return Skill.SPECIALIST;
        }
        return handles(ticketType) ? Skill.HANDLES : Skill.NO;
    }

    public enum Skill {
        SPECIALIST("Specialist"),
        HANDLES("Handles"),
        NO("Doesn't handle");

        private final String label;

        Skill(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }
}
