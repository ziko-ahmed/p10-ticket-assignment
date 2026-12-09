package io.prosperr.assignment.service;

import static io.prosperr.assignment.domain.TicketStatus.ASSIGNED;
import static io.prosperr.assignment.domain.TicketStatus.IN_PROGRESS;
import static io.prosperr.assignment.domain.TicketStatus.RESOLVED;
import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.Notification;
import io.prosperr.assignment.domain.NotificationKind;
import io.prosperr.assignment.domain.OwnerChange;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.support.IntegrationTest;
import io.prosperr.assignment.support.Teams;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

/** Renaming, removing and deleting: what is allowed, and what happens to tickets and teams. */
@RecordApplicationEvents
class RecordChangesTest extends IntegrationTest {

    @Autowired
    private ApplicationEvents events;

    @Autowired
    private TeamService teams;

    @Autowired
    private ClientService clients;

    @Autowired
    private AgentService agents;

    @Autowired
    private UserService users;

    @Autowired
    private TicketTypeService ticketTypes;

    @Autowired
    private LeaveService leaves;

    @Autowired
    private AssignmentService assignments;

    @Autowired
    private TicketService tickets;

    @Autowired
    private EscalationService escalations;

    @Autowired
    private NotificationService notifications;

    @BeforeEach
    void setUp() {
        agents.create("asha", "Asha", null, Set.of());
        agents.create("ravi", "Ravi", null, Set.of());
        clients.create("acme", "Acme", StrategyName.ROUND_ROBIN);
        clients.addMember("acme", "asha");
        clients.addMember("acme", "ravi");
    }

    private Ticket send(String ticketId) {
        assignments.assign(new TicketRequest("acme", ticketId, "claim"));
        return tickets.get(ticketId);
    }

    @Test
    void aClientCanBeRenamedAndOnlyAnUnusedOneDeleted() {
        assertThat(clients.rename("acme", " Acme Ltd ").client().name()).isEqualTo("Acme Ltd");

        clients.create("typo", "Typo", StrategyName.ROUND_ROBIN);
        clients.addMember("typo", "asha");
        clients.delete("typo");
        assertThat(clients.listAll()).extracting(view -> view.client().id()).containsExactly("acme");

        send("T-1");
        assertThatThrownBy(() -> clients.delete("acme")).isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Deactivate");
    }

    @Test
    void aClientWithOpenTicketsStaysActiveAndADeactivatedOneTakesNoNewTickets() {
        Ticket ticket = send("T-1");
        assertThatThrownBy(() -> clients.setActive("acme", false)).hasMessageContaining("1 open ticket");

        tickets.changeStatus("T-1", IN_PROGRESS);
        tickets.changeStatus("T-1", RESOLVED);
        clients.setActive("acme", false);

        assertThatThrownBy(() -> send("T-2")).hasMessageContaining("deactivated");
        assertThat(assignments.assign(new TicketRequest("acme", "T-1", "claim")).agentId())
                .isEqualTo(ticket.agentId());
        assertThatThrownBy(() -> clients.addMember("acme", "asha")).hasMessageContaining("deactivated");

        clients.setActive("acme", true);
        assertThat(send("T-2").agentId()).isNotNull();
    }

    @Test
    void removingAnAgentFromAClientMovesNotStartedTicketsOnly() {
        send("T-1"); // Asha
        send("T-2"); // Ravi
        send("T-3"); // Asha
        tickets.changeStatus("T-1", IN_PROGRESS);

        TicketMoves.Moved moved = clients.removeMemberAndMove("acme", "asha");

        assertThat(moved.toAgents()).isEqualTo(1);
        assertThat(tickets.get("T-1").agentId()).isEqualTo("asha");
        assertThat(tickets.get("T-3").agentId()).isEqualTo("ravi");
    }

    @Test
    void anAgentWithStartedTicketsCannotBeDeactivated() {
        send("T-1");
        send("T-2");
        send("T-3");
        tickets.changeStatus("T-1", IN_PROGRESS);

        assertThatThrownBy(() -> agents.setActive("asha", false)).hasMessageContaining("T-1");
        assertThat(agents.get("asha").active()).isTrue();
        assertThat(tickets.get("T-3").agentId()).isEqualTo("asha");

        tickets.changeStatus("T-1", RESOLVED);
        assertThat(agents.setActive("asha", false).toAgents()).isEqualTo(1);
        assertThat(tickets.get("T-3").agentId()).isEqualTo("ravi");
        assertThat(tickets.get("T-3").status()).isEqualTo(ASSIGNED);
    }

    @Test
    void onlyAnAgentWithNoTicketsAndNoLoginCanBeDeleted() {
        agents.create("typo", "Typo", null, Set.of());
        clients.addMember("acme", "typo");
        leaves.mark("typo", TODAY, null);
        users.createAgentLogin("typo@example.com", "Typo", "typo", "password-123");
        assertThatThrownBy(() -> agents.delete("typo")).hasMessageContaining("login");

        UserAccount manager = users.create("m@example.com", "Mira", Role.ADMIN, "password-123");
        UserAccount login = users.listAll().stream().filter(UserAccount::isAgent).findFirst().orElseThrow();
        users.delete(manager.id(), login.id());
        agents.delete("typo");
        assertThat(agents.listAll()).extracting(agent -> agent.id()).containsExactly("asha", "ravi");

        send("T-1");
        assertThatThrownBy(() -> agents.delete("asha")).hasMessageContaining("Deactivate");
    }

    @Test
    void aSupervisorWhoLeavesStopsLeadingButTheTeamStays() {
        UserAccount manager = users.create("m@example.com", "Mira", Role.ADMIN, "password-123");
        UserAccount sam = users.create("s@example.com", "Sam", Role.SUPERVISOR, "password-123");
        UserAccount gita = users.create("g@example.com", "Gita", Role.SUPERVISOR, "password-123");
        Team claims = Teams.team(teams, "Claims", sam.id(), manager.id(), "asha");
        Team refunds = Teams.team(teams, "Refunds", gita.id(), null, "asha", "ravi");

        users.delete(manager.id(), sam.id());
        users.update(gita.id(), null, "Gita", Role.ADMIN, true);

        assertThat(teams.get(claims.id()).leadIds()).isEmpty();
        assertThat(teams.get(claims.id()).agentIds()).containsExactly("asha");
        assertThat(teams.get(refunds.id()).leadIds()).isEmpty();
        assertThat(teams.of("asha")).hasSize(2);
    }

    @Test
    void loginsKeepAManagerAndAUniqueEmail() {
        UserAccount manager = users.create("m@example.com", "Mira", Role.ADMIN, "password-123");
        UserAccount sam = users.create("s@example.com", "Sam", Role.SUPERVISOR, "password-123");

        assertThatThrownBy(() -> users.delete(manager.id(), manager.id())).hasMessageContaining("own login");
        assertThatThrownBy(() -> users.delete(sam.id(), manager.id())).hasMessageContaining("active admin");
        assertThatThrownBy(() -> users.update(sam.id(), "M@example.com", "Sam", Role.SUPERVISOR, true))
                .isInstanceOf(AlreadyExistsException.class);
        assertThat(users.update(sam.id(), "sam@example.com", "Sam", Role.SUPERVISOR, true).email())
                .isEqualTo("sam@example.com");
        assertThat(users.credentials("sam@example.com")).isPresent();
    }

    @Test
    void escalationsGoToTheTeamsOwnManager() {
        UserAccount mira = users.create("m@example.com", "Mira", Role.ADMIN, "password-123");
        UserAccount dev = users.create("d@example.com", "Dev", Role.ADMIN, "password-123");
        UserAccount sam = users.create("s@example.com", "Sam", Role.SUPERVISOR, "password-123");
        Teams.team(teams, "Sam's team", sam.id(), dev.id(), "asha", "ravi");
        leaves.mark("asha", TODAY, null);
        leaves.mark("ravi", TODAY, null);
        assertThatThrownBy(() -> send("T-1")).hasMessageContaining("Queue");

        clock.moveTo(clock.instant().plus(Duration.ofMinutes(16)));
        escalations.escalateOverdue();

        assertThat(notifications.recent(dev.id())).extracting(Notification::kind)
                .containsExactly(NotificationKind.ESCALATED);
        assertThat(notifications.recent(mira.id())).isEmpty();
    }

    @Test
    void onlyAnUnusedTicketTypeCanBeDeleted() {
        ticketTypes.create("refund", "Refund", 2);
        agents.update("asha", null, null, null, Set.of("refund"));
        assertThatThrownBy(() -> ticketTypes.delete("refund")).hasMessageContaining("Asha");
        agents.update("asha", null, null, null, Set.of());
        ticketTypes.delete("refund");

        assertThatThrownBy(() -> ticketTypes.delete("claim")).hasMessageContaining("default");
        assertThat(ticketTypes.listAll()).extracting(type -> type.code()).containsExactly("claim");
    }

    @Test
    void leaveDatesCanBeChanged() {
        send("T-1"); // Asha
        Leave later = leaves.mark("asha", TODAY.plusDays(3), null);
        leaves.mark("asha", TODAY.plusDays(6), null);

        assertThatThrownBy(() -> leaves.change(later.id(), TODAY.plusDays(6), null, DayPart.FULL))
                .hasMessageContaining("Overlaps");
        MarkedLeave changed = leaves.change(later.id(), TODAY, TODAY.plusDays(1), DayPart.FULL);

        assertThat(changed.toAgents()).isEqualTo(1);
        assertThat(tickets.get("T-1").agentId()).isEqualTo("ravi");
        assertThatThrownBy(() -> leaves.changeOwn("ravi", later.id(), TODAY, null, DayPart.FULL))
                .hasMessageContaining("not found");
    }

    @Test
    void backFromAMorningOffDoesNotMeanEveryTicketUntilCaughtUp() {
        clients.setStrategy("acme", StrategyName.LEAST_LOADED);
        clock.moveTo(clock.instant().plus(Duration.ofDays(1))); // nobody was added today
        leaves.mark("ravi", TODAY.plusDays(1), null, DayPart.MORNING);
        for (int i = 1; i <= 4; i++) {
            assertThat(send("AM-" + i).agentId()).isEqualTo("asha");
        }

        clock.moveTo(clock.instant().plus(Duration.ofHours(4))); // 2 pm
        List<String> afternoon = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            afternoon.add(send("PM-" + i).agentId());
        }

        assertThat(afternoon).containsOnly("asha", "ravi");
        assertThat(afternoon.stream().filter("ravi"::equals)).hasSize(2);
    }

    @Test
    void aChangeOfOwnerIsAnnouncedButAFirstAssignmentIsNot() {
        send("T-1"); // Asha
        assertThat(events.stream(OwnerChange.class)).isEmpty();

        leaves.mark("asha", TODAY, null);

        assertThat(events.stream(OwnerChange.class)).singleElement()
                .satisfies(change -> assertThat(change.agentId()).isEqualTo("ravi"));
    }

    @Test
    void thePreviewNamesTheNextAgentAndRecordsNothing() {
        send("T-1"); // Asha

        AssignmentService.Preview next = assignments.preview("acme", "claim");

        assertThat(next.agentName()).isEqualTo("Ravi");
        assertThat(next.reason()).contains("after Asha");
        assertThat(assignments.list("acme", null, null)).hasSize(1);
        assertThat(send("T-2").agentId()).isEqualTo("ravi");
    }
}
