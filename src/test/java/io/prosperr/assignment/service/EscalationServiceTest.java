package io.prosperr.assignment.service;

import static io.prosperr.assignment.domain.TicketStatus.IN_PROGRESS;
import static io.prosperr.assignment.support.TestTimes.MONDAY_10AM;
import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.domain.NoAvailableAgentException;
import io.prosperr.assignment.domain.Notification;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.support.IntegrationTest;
import io.prosperr.assignment.support.Teams;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Up the hierarchy: what a supervisor leaves for 15 minutes reaches the manager, once per wait. */
class EscalationServiceTest extends IntegrationTest {

    @Autowired
    private TeamService teams;

    @Autowired
    private EscalationService escalation;

    @Autowired
    private AssignmentService assignments;

    @Autowired
    private QueueService queue;

    @Autowired
    private TicketService tickets;

    @Autowired
    private NotificationService notifications;

    @Autowired
    private AgentService agents;

    @Autowired
    private ClientService clients;

    @Autowired
    private LeaveService leaves;

    @Autowired
    private UserService users;

    private UserAccount sam;
    private UserAccount mira;

    @BeforeEach
    void team() {
        agents.create("vikram", "Vikram", null, Set.of());
        agents.create("asha", "Asha", null, Set.of());
        clients.create("globex", "Globex", StrategyName.LEAST_LOADED);
        clients.addMember("globex", "vikram");
        clients.addMember("globex", "asha");
        sam = users.create("sam@example.com", "Sam", Role.SUPERVISOR, "sam-pass-123");
        mira = users.create("mira@example.com", "Mira", Role.ADMIN, "mira-pass-123");
        Teams.team(teams, "Sam's team", sam.id(), null, "vikram", "asha");
    }

    private void waitingTicket(String ticketId) {
        assertThatThrownBy(() -> assignments.assign(new TicketRequest("globex", ticketId, "claim")))
                .isInstanceOf(NoAvailableAgentException.class);
    }

    @Test
    void aTicketLeftInTheQueueReachesTheManagerAfter15MinutesOnce() {
        leaves.mark("vikram", TODAY, null);
        leaves.mark("asha", TODAY, null);
        waitingTicket("G-1");
        assertThat(messages(sam)).hasSize(1);

        clock.moveTo(MONDAY_10AM.plus(Duration.ofMinutes(14)));
        assertThat(escalation.escalateOverdue()).isZero();
        assertThat(queue.view(sam).waiting().getFirst().overdue()).isFalse();

        clock.moveTo(MONDAY_10AM.plus(Duration.ofMinutes(15)));
        assertThat(escalation.escalateOverdue()).isEqualTo(1);
        assertThat(escalation.escalateOverdue()).isZero();

        assertThat(messages(mira)).containsExactly(
                "Escalated: G-1 for Globex has waited in the Queue over 15 minutes");
        assertThat(messages(sam)).hasSize(1);
        assertThat(queue.view(sam).waiting().getFirst().overdue()).isTrue();
    }

    @Test
    void anUndecidedHandoverIsEscalatedButADecidedOneIsNot() {
        assertThat(assignments.assign(new TicketRequest("globex", "G-1", "claim")).agentId()).isEqualTo("vikram");
        assertThat(assignments.assign(new TicketRequest("globex", "G-2", "claim")).agentId()).isEqualTo("asha");
        tickets.changeOwnStatus("vikram", "G-1", IN_PROGRESS);
        tickets.changeOwnStatus("asha", "G-2", IN_PROGRESS);
        queue.requestHandover("vikram", "G-1", "Going home sick");
        long decided = queue.requestHandover("asha", "G-2", "Stuck").id();
        queue.decline(sam, decided, "Ask Vikram for help");

        clock.moveTo(MONDAY_10AM.plus(Duration.ofMinutes(20)));

        assertThat(escalation.escalateOverdue()).isEqualTo(1);
        assertThat(messages(mira)).containsExactly(
                "Escalated: nobody has decided the hand-over of G-1 for over 15 minutes");
    }

    @Test
    void nothingWaitingMeansNothingEscalated() {
        assignments.assign(new TicketRequest("globex", "G-1", "claim"));

        clock.moveTo(MONDAY_10AM.plus(Duration.ofHours(2)));

        assertThat(escalation.escalateOverdue()).isZero();
        assertThat(messages(mira)).isEmpty();
    }

    private List<String> messages(UserAccount who) {
        return notifications.recent(who.id()).stream().map(Notification::message).toList();
    }
}
