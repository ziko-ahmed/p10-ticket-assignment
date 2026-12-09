package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Leave;
import java.time.LocalDate;
import java.util.List;

/** One day at a glance: every client, who can take its tickets, and how many each agent got. */
public record TodayView(LocalDate date, List<ClientDay> clients) {

    public record ClientDay(Client client, List<MemberDay> members, long noAgentAttempts) {

        public boolean covered() {
            return members.stream().anyMatch(MemberDay::available);
        }
    }

    /** {@code leave} is the leave covering this day, or null. */
    public record MemberDay(Agent agent, Leave leave, long ticketsHere, long ticketsAllClients) {

        public boolean available() {
            return leave == null;
        }
    }
}
