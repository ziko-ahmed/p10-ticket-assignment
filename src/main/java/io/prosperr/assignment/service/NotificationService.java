package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Notification;
import io.prosperr.assignment.domain.NotificationKind;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.domain.port.ClientRepository;
import io.prosperr.assignment.domain.port.NotificationRepository;
import io.prosperr.assignment.domain.port.TeamRepository;
import io.prosperr.assignment.domain.port.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * In-app messages that follow the teams. A waiting ticket goes to the leads of every team that has one of that
 * client's agents and covers the ticket's type; a hand-over request to the leads of the agent's teams. With no lead to
 * tell, the managers. Escalations go to those teams' managers, or every manager if none is set.
 */
@Service
@Transactional
public class NotificationService {

    private static final int RECENT = 20;

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final TeamRepository teams;
    private final ClientRepository clients;
    private final Clock clock;

    public NotificationService(
            NotificationRepository notifications,
            UserRepository users,
            TeamRepository teams,
            ClientRepository clients,
            Clock clock) {
        this.notifications = notifications;
        this.users = users;
        this.teams = teams;
        this.clients = clients;
        this.clock = clock;
    }

    public void ticketWaiting(Client client, String ticketId, String ticketType, String why) {
        send(leadsOrManagers(teamsFor(membersOf(client.id()), client.id(), ticketType)), NotificationKind.NO_AGENT,
                ticketId, ticketId + " for " + client.name() + " is waiting in the Queue: " + why);
    }

    public void handoverRequested(String agentId, String agentName, Ticket ticket, String reason) {
        List<Team> covering = teamsFor(List.of(agentId), ticket.clientId(), ticket.ticketType());
        List<Team> theirs = covering.isEmpty() ? teamsFor(List.of(agentId), null, null) : covering;
        send(leadsOrManagers(theirs), NotificationKind.HANDOVER_REQUEST, ticket.id(),
                agentName + " asks to hand over " + ticket.id() + ": " + reason);
    }

    /**
     * Tells the managers, once per wait: nothing was sent about this ticket's escalation since {@code since}.
     * {@code agentIds} are the agents involved; the managers of their teams that cover the ticket hear.
     */
    public boolean escalate(String ticketId, String clientId, String ticketType, Collection<String> agentIds,
            Instant since, String message) {
        if (notifications.sentSince(NotificationKind.ESCALATED, ticketId, since)) {
            return false;
        }
        Set<Long> over = new HashSet<>();
        teamsFor(agentIds, clientId, ticketType).forEach(team -> over.addAll(team.managerIds()));
        List<UserAccount> found = managers().stream().filter(user -> over.contains(user.id())).toList();
        send(found.isEmpty() ? managers() : found, NotificationKind.ESCALATED, ticketId, message);
        return true;
    }

    /** For a hand-over: the ticket tells which client and type. A missing ticket matches every team. */
    public boolean escalate(String ticketId, Ticket ticket, Collection<String> agentIds, Instant since,
            String message) {
        return escalate(ticketId, ticket == null ? null : ticket.clientId(),
                ticket == null ? null : ticket.ticketType(), agentIds, since, message);
    }

    @Transactional(readOnly = true)
    public List<Notification> recent(long userId) {
        return notifications.recent(userId, RECENT);
    }

    @Transactional(readOnly = true)
    public long unread(long userId) {
        return notifications.unread(userId);
    }

    public void markAllRead(long userId) {
        notifications.markAllRead(userId, Instant.now(clock));
    }

    /** Teams with at least one of these agents that cover this client and type. */
    private List<Team> teamsFor(Collection<String> agentIds, String clientId, String ticketType) {
        return teams.listAll().stream()
                .filter(team -> team.covers(clientId, ticketType))
                .filter(team -> agentIds.stream().anyMatch(team::has))
                .toList();
    }

    private List<UserAccount> leadsOrManagers(List<Team> found) {
        Set<Long> leadIds = new HashSet<>();
        found.forEach(team -> leadIds.addAll(team.leadIds()));
        List<UserAccount> leads = active().stream()
                .filter(user -> user.isSupervisor() && leadIds.contains(user.id()))
                .toList();
        return leads.isEmpty() ? managers() : leads;
    }

    private List<String> membersOf(String clientId) {
        return clients.members(clientId).stream().map(member -> member.agent().id()).toList();
    }

    private List<UserAccount> managers() {
        return active().stream().filter(UserAccount::isAdmin).toList();
    }

    private List<UserAccount> active() {
        return users.listAll().stream().filter(UserAccount::active).toList();
    }

    private void send(List<UserAccount> to, NotificationKind kind, String ticketId, String message) {
        Instant now = Instant.now(clock);
        to.forEach(user -> notifications.add(
                new Notification(null, user.id(), kind, ticketId, message, now, false)));
    }
}
