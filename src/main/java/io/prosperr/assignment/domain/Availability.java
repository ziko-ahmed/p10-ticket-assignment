package io.prosperr.assignment.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Availability {

    public record Skip(Agent agent, String why) {}

    /** {@code specialists}: everyone eligible is a specialist in the type. {@code fallback}: nobody free handles it. */
    public record Candidates(List<Member> eligible, List<Skip> skipped, boolean fallback, boolean specialists) {

        public Candidates(List<Member> eligible, List<Skip> skipped, boolean fallback) {
            this(eligible, skipped, fallback, false);
        }
    }

    private Availability() {}

    public static Candidates find(
            List<Member> members, List<Leave> leaves, LocalDate day, String ticketType) {
        Map<String, Leave> onLeave = new HashMap<>();
        for (Leave leave : leaves) {
            if (leave.dates().contains(day)) {
                onLeave.put(leave.agentId(), leave);
            }
        }

        List<Member> available = new ArrayList<>();
        List<Skip> skipped = new ArrayList<>();
        for (Member member : members) {
            Leave leave = onLeave.get(member.agent().id());
            if (leave != null) {
                skipped.add(new Skip(member.agent(), "on leave " + leave.label()));
            } else {
                available.add(member);
            }
        }

        if (available.isEmpty()) {
            return new Candidates(List.of(), List.copyOf(skipped), false);
        }

        List<Member> handlers = available.stream().filter(m -> m.agent().handles(ticketType)).toList();
        if (handlers.isEmpty()) {
            return new Candidates(List.copyOf(available), List.copyOf(skipped), true);
        }

        for (Member member : available) {
            if (!member.agent().handles(ticketType)) {
                skipped.add(new Skip(member.agent(), "doesn't handle " + ticketType));
            }
        }
        List<Member> specialists = handlers.stream().filter(m -> m.agent().specialistIn(ticketType)).toList();
        if (specialists.isEmpty()) {
            return new Candidates(handlers, List.copyOf(skipped), false, false);
        }
        for (Member member : handlers) {
            if (!member.agent().specialistIn(ticketType)) {
                skipped.add(new Skip(member.agent(), "not a " + ticketType + " specialist"));
            }
        }
        return new Candidates(specialists, List.copyOf(skipped), false, true);
    }

    /**
     * "Neha (on leave 08 Dec), Pooja, Rohan (doesn't handle claim)". Leave is listed per person, since its dates
     * differ; skips for the ticket type are grouped, since a client can have many people from other teams.
     */
    public static String describe(List<Skip> skipped) {
        Map<String, List<String>> byType = new LinkedHashMap<>();
        List<String> parts = new ArrayList<>();
        for (Skip skip : skipped) {
            if (skip.why().startsWith("on leave")) {
                parts.add(skip.agent().name() + " (" + skip.why() + ")");
            } else {
                byType.computeIfAbsent(skip.why(), why -> new ArrayList<>()).add(skip.agent().name());
            }
        }
        byType.forEach((why, names) -> parts.add(String.join(", ", names) + " (" + why + ")"));
        return String.join(", ", parts);
    }
}
