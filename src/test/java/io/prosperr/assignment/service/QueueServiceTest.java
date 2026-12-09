package io.prosperr.assignment.service;

import static io.prosperr.assignment.domain.TicketStatus.ASSIGNED;
import static io.prosperr.assignment.domain.TicketStatus.IN_PROGRESS;
import static io.prosperr.assignment.domain.TicketStatus.IN_QUEUE;
import static io.prosperr.assignment.domain.TicketStatus.RESOLVED;
import static io.prosperr.assignment.support.TestTimes.MONDAY_10AM;
import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.AssignmentStatus;
import io.prosperr.assignment.domain.HandoverRequest;
import io.prosperr.assignment.domain.HandoverStatus;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.NoAvailableAgentException;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.Notification;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.QueueView.AgentLoad;
import io.prosperr.assignment.support.IntegrationTest;
import io.prosperr.assignment.support.Teams;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The Queue, tickets moving when their owner is on leave, and hand-overs, with alerts following the hierarchy.
 * Acme: Asha, Ravi, Neha. Globex: Vikram, Asha. Mira is the manager; Olivia leads Vikram and Asha, Omar leads
 * Ravi and Neha.
 */
class QueueServiceTest extends IntegrationTest {

    @Autowired
    private TeamService teamService;

    @Autowired
    private QueueService queue;

    @Autowired
    private AssignmentService assignments;

    @Autowired
    private TicketService tickets;

    @Autowired
    private TicketMoves moves;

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

    private UserAccount ops;
    private UserAccount omar;
    private io.prosperr.assignment.domain.Team omars;
    private UserAccount mira;
    private UserAccount agentLogin;

    @BeforeEach
    void teams() {
        for (String id : List.of("asha", "ravi", "neha", "vikram")) {
            agents.create(id, Character.toUpperCase(id.charAt(0)) + id.substring(1), null, Set.of());
        }
        clients.create("acme", "Acme", StrategyName.ROUND_ROBIN);
        clients.create("globex", "Globex", StrategyName.ROUND_ROBIN);
        List.of("asha", "ravi", "neha").forEach(id -> clients.addMember("acme", id));
        List.of("vikram", "asha").forEach(id -> clients.addMember("globex", id));

        ops = users.create("ops@example.com", "Olivia", Role.SUPERVISOR, "ops-pass-123");
        omar = users.create("omar@example.com", "Omar", Role.SUPERVISOR, "ops-pass-123");
        mira = users.create("mira@example.com", "Mira", Role.ADMIN, "mira-pass-123");
        Teams.team(teamService, "Olivia's team", ops.id(), null, "vikram", "asha");
        omars = Teams.team(teamService, "Omar's team", omar.id(), null, "ravi", "neha");
        agentLogin = users.createAgentLogin("ravi@example.com", "Ravi", "ravi", "agent-pass-123");
    }

    private String assign(String clientId, String ticketId) {
        return assignments.assign(new TicketRequest(clientId, ticketId, "claim")).agentId();
    }

    private List<String> reasons(String clientId) {
        return assignments.list(clientId, null, null).stream().map(Assignment::reason).toList();
    }

    @Test
    void d12NobodyAvailableSoOpsAssignByHand() {
        leaves.mark("vikram", TODAY, null);
        leaves.mark("asha", TODAY, null);

        assertThatThrownBy(() -> assign("globex", "G-1"))
                .isInstanceOf(NoAvailableAgentException.class)
                .hasMessageContaining("waits in the Queue");
        assertThat(tickets.get("G-1").status()).isEqualTo(IN_QUEUE);
        assertThat(messages(ops)).containsExactly("G-1 for Globex is waiting in the Queue: no available agent: "
                + "Vikram (on leave 07 Dec), Asha (on leave 07 Dec)");
        assertThat(messages(omar)).isEmpty();
        assertThat(messages(mira)).isEmpty();
        assertThat(messages(agentLogin)).isEmpty();
        assertThat(queue.view(ops).waiting()).extracting(w -> w.ticket().id()).containsExactly("G-1");
        assertThat(queue.view(ops).available()).extracting(c -> c.agent().id()).containsExactly("neha", "ravi");

        Assignment picked = queue.assignFromQueue(ops, "G-1", "ravi");

        assertThat(picked.agentName()).isEqualTo("Ravi");
        assertThat(picked.reason()).isEqualTo("assigned by hand by Olivia; Ravi doesn't work for Globex");
        assertThat(tickets.get("G-1").agentId()).isEqualTo("ravi");
        assertThat(tickets.get("G-1").status()).isEqualTo(ASSIGNED);
        assertThat(queue.view(ops).waiting()).isEmpty();
        assertThatThrownBy(() -> queue.assignFromQueue(omar, "G-1", "neha"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Someone else already moved G-1: it's with Ravi");
    }

    @Test
    void theMainAppRetryingAWaitingTicketGetsSomeoneOnceTheyAreBack() {
        long leave = leaves.mark("vikram", TODAY, null).id();
        leaves.mark("asha", TODAY, null);
        assertThatThrownBy(() -> assign("globex", "G-1")).isInstanceOf(NoAvailableAgentException.class);
        assertThatThrownBy(() -> assign("globex", "G-1")).isInstanceOf(NoAvailableAgentException.class);
        assertThat(messages(ops)).hasSize(1);
        assertThatThrownBy(() -> assign("acme", "G-1")).isInstanceOf(AlreadyExistsException.class);

        leaves.end(leave);

        assertThat(assign("globex", "G-1")).isEqualTo("vikram");
        assertThat(tickets.get("G-1").status()).isEqualTo(ASSIGNED);
    }

    @Test
    void aWaitingTicketTellsEverySupervisorWithAgentsOnThatClient() {
        leaves.mark("asha", TODAY, null);
        leaves.mark("ravi", TODAY, null);
        leaves.mark("neha", TODAY, null);

        assertThatThrownBy(() -> assign("acme", "A-1")).isInstanceOf(NoAvailableAgentException.class);

        assertThat(messages(ops)).hasSize(1);
        assertThat(messages(omar)).hasSize(1);
        assertThat(messages(mira)).isEmpty();
    }

    @Test
    void withNoActiveSupervisorTheManagerHears() {
        users.update(ops.id(), null, "Olivia", Role.SUPERVISOR, false);
        leaves.mark("vikram", TODAY, null);
        leaves.mark("asha", TODAY, null);

        assertThatThrownBy(() -> assign("globex", "G-1")).isInstanceOf(NoAvailableAgentException.class);

        assertThat(messages(ops)).isEmpty();
        assertThat(messages(omar)).isEmpty();
        assertThat(messages(mira)).singleElement().asString().startsWith("G-1 for Globex is waiting");
        assertThat(messages(agentLogin)).isEmpty();
    }

    @Test
    void aLeadMustBeAnActiveSupervisorAndAManagerAManager() {
        assertThatThrownBy(() -> teamService.update(omars.id(), null, null, Set.of(mira.id()), null, null, null))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> teamService.update(omars.id(), null, null, Set.of(agentLogin.id()), null, null,
                null)).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> teamService.update(omars.id(), null, null, null, Set.of(omar.id()), null, null))
                .isInstanceOf(InvalidRequestException.class);
        teamService.removeAgent(omars.id(), "ravi");

        assertThat(teamService.of("ravi")).isEmpty();
        assertThat(teamService.of("neha")).extracting(team -> team.name()).containsExactly("Omar's team");
    }

    @Test
    void aClientWithNoAgentsYetSendsTicketsToTheQueue() {
        clients.create("initech", "Initech", StrategyName.ROUND_ROBIN);

        assertThatThrownBy(() -> assign("initech", "I-1")).isInstanceOf(NoAvailableAgentException.class);

        assertThat(tickets.get("I-1").status()).isEqualTo(IN_QUEUE);
        assertThat(messages(mira)).singleElement().asString().endsWith("this client has no agents");
        assertThat(messages(ops)).isEmpty();
    }

    @Test
    void whoHasWhatShowsEachAgentsOpenTicketsByClient() {
        assign("acme", "A-1");
        assign("acme", "A-2");
        assign("acme", "A-3");
        assign("acme", "A-4");
        assign("globex", "G-1");
        assign("globex", "G-2");
        tickets.changeOwnStatus("asha", "A-1", IN_PROGRESS);
        tickets.changeOwnStatus("asha", "A-1", RESOLVED);

        QueueView.AgentLoad asha = queue.view(ops).workload().stream()
                .filter(load -> load.agent().id().equals("asha"))
                .findFirst()
                .orElseThrow();

        assertThat(asha.tickets()).extracting(t -> t.ticket().id()).containsExactly("A-4", "G-2");
        assertThat(asha.perClient()).containsExactly(Map.entry("Acme", 1L), Map.entry("Globex", 1L));
        assertThat(queue.view(ops).workload()).extracting(load -> load.agent().name())
                .containsExactly("Asha", "Neha", "Ravi", "Vikram");
    }

    @Test
    void d13NotStartedMovesOnLeaveAndStartedWaitsForAnApprovedHandover() {
        assign("acme", "A-1");
        assign("acme", "A-2");
        assertThat(assign("acme", "A-3")).isEqualTo("neha");
        assertThat(assign("acme", "A-4")).isEqualTo("asha");
        assertThat(assign("acme", "A-5")).isEqualTo("ravi");
        assertThat(assign("acme", "A-6")).isEqualTo("neha");
        tickets.changeOwnStatus("neha", "A-3", IN_PROGRESS);

        leaves.mark("neha", TODAY, null);

        Ticket moved = tickets.get("A-6");
        assertThat(moved.agentId()).isIn("asha", "ravi");
        assertThat(moved.status()).isEqualTo(ASSIGNED);
        assertThat(reasons("acme")).anyMatch(r -> r.startsWith("re-assigned: Neha on leave 07 Dec; round_robin"));
        Ticket started = tickets.get("A-3");
        assertThat(started.agentId()).isEqualTo("neha");
        assertThat(started.status()).isEqualTo(IN_PROGRESS);

        HandoverRequest asked = queue.requestHandover("neha", "A-3", "Off sick, can't finish it");
        assertThat(messages(omar)).containsExactly("Neha asks to hand over A-3: Off sick, can't finish it");
        assertThat(messages(ops)).isEmpty();
        assertThat(queue.view(ops).handovers()).extracting(h -> h.ticket().id()).containsExactly("A-3");

        Optional<Assignment> approved = queue.approve(ops, asked.id(), null);

        assertThat(approved).isPresent();
        assertThat(approved.get().agentId()).isIn("asha", "ravi");
        assertThat(approved.get().reason())
                .startsWith("handed over: Neha asked (Off sick, can't finish it), approved by Olivia; round_robin");
        assertThat(tickets.get("A-3").status()).isEqualTo(ASSIGNED);
        assertThat(tickets.desk("neha").open()).isEmpty();
        assertThat(queue.view(ops).handovers()).isEmpty();
        assertThat(assignments.list("acme", "neha", null))
                .filteredOn(a -> a.ticketId().equals("A-3"))
                .extracting(Assignment::status)
                .containsExactly(AssignmentStatus.MOVED);
    }

    @Test
    void leaveMarkedInAdvanceMovesTicketsOnTheDayItStarts() {
        assign("acme", "A-1");
        assign("acme", "A-2");
        assertThat(assign("acme", "A-3")).isEqualTo("neha");
        leaves.mark("neha", TODAY.plusDays(1), null);
        assertThat(moves.moveOffAgentsOnLeave()).isZero();
        assertThat(tickets.get("A-3").agentId()).isEqualTo("neha");

        clock.moveTo(MONDAY_10AM.plus(Duration.ofDays(1)));

        assertThat(moves.moveOffAgentsOnLeave()).isEqualTo(1);
        assertThat(tickets.get("A-3").agentId()).isIn("asha", "ravi");
        assertThat(moves.moveOffAgentsOnLeave()).isZero();
    }

    @Test
    void aNotStartedTicketGoesToTheQueueWhenNobodyElseIsIn() {
        assertThat(assign("globex", "G-1")).isEqualTo("vikram");
        leaves.mark("asha", TODAY, null);

        leaves.mark("vikram", TODAY, null);

        assertThat(tickets.get("G-1").status()).isEqualTo(IN_QUEUE);
        assertThat(tickets.get("G-1").agentId()).isNull();
        assertThat(messages(ops)).singleElement().asString().startsWith("G-1 for Globex is waiting");
    }

    @Test
    void handoverRules() {
        assign("acme", "A-1");
        assertThat(assign("acme", "A-2")).isEqualTo("ravi");

        assertThatThrownBy(() -> queue.requestHandover("ravi", "A-2", "busy"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageStartingWith("Only started tickets need a hand-over");
        assertThatThrownBy(() -> queue.requestHandover("neha", "A-2", "busy"))
                .isInstanceOf(NotFoundException.class);

        tickets.changeOwnStatus("ravi", "A-2", IN_PROGRESS);
        assertThatThrownBy(() -> queue.requestHandover("ravi", "A-2", "  "))
                .isInstanceOf(InvalidRequestException.class);
        HandoverRequest first = queue.requestHandover("ravi", "A-2", "busy");
        assertThatThrownBy(() -> queue.requestHandover("ravi", "A-2", "busy"))
                .isInstanceOf(AlreadyExistsException.class);

        HandoverRequest declined = queue.decline(ops, first.id(), "Finish it first, it's nearly done");
        assertThat(declined.status()).isEqualTo(HandoverStatus.DECLINED);
        assertThat(tickets.get("A-2").agentId()).isEqualTo("ravi");
        assertThat(tickets.desk("ravi").open().getFirst().handover().answer())
                .isEqualTo("Finish it first, it's nearly done");
        assertThatThrownBy(() -> queue.approve(ops, first.id(), null))
                .isInstanceOf(InvalidRequestException.class);

        queue.requestHandover("ravi", "A-2", "still busy");
        tickets.changeOwnStatus("ravi", "A-2", RESOLVED);
        assertThat(tickets.desk("ravi").doneToday().getFirst().handover().status()).isEqualTo(HandoverStatus.CLOSED);
        assertThat(queue.view(ops).handovers()).isEmpty();
    }

    @Test
    void approvingWhenNobodyElseIsInSendsTheTicketToTheQueue() {
        assertThat(assign("globex", "G-1")).isEqualTo("vikram");
        tickets.changeOwnStatus("vikram", "G-1", IN_PROGRESS);
        leaves.mark("asha", TODAY, null);
        HandoverRequest asked = queue.requestHandover("vikram", "G-1", "Going home sick");

        assertThat(queue.approve(ops, asked.id(), null)).isEmpty();

        assertThat(tickets.get("G-1").status()).isEqualTo(IN_QUEUE);
        assertThat(queue.view(ops).waiting()).extracting(w -> w.ticket().id()).containsExactly("G-1");
    }

    @Test
    void opsReassignDirectlyWhenTheAgentCannotAsk() {
        assign("acme", "A-1");
        assertThat(assign("acme", "A-2")).isEqualTo("ravi");
        tickets.changeOwnStatus("ravi", "A-2", IN_PROGRESS);
        leaves.mark("ravi", TODAY, null);
        assertThat(tickets.get("A-2").agentId()).isEqualTo("ravi");

        Assignment moved = queue.reassign(ops, "A-2", "neha").orElseThrow();

        assertThat(moved.reason()).isEqualTo("re-assigned by Olivia, no request");
        assertThat(tickets.get("A-2").agentId()).isEqualTo("neha");
        assertThat(tickets.get("A-2").status()).isEqualTo(ASSIGNED);
    }

    @Test
    void byHandOnlyToSomeoneWhoCanWorkToday() {
        leaves.mark("vikram", TODAY, null);
        leaves.mark("asha", TODAY, null);
        assertThatThrownBy(() -> assign("globex", "G-1")).isInstanceOf(NoAvailableAgentException.class);
        agents.update("neha", null, null, false, null);

        assertThatThrownBy(() -> queue.assignFromQueue(ops, "G-1", "asha"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Asha is on leave 07 Dec");
        assertThatThrownBy(() -> queue.assignFromQueue(omar, "G-1", "neha"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Pick an active agent");
        assertThat(tickets.get("G-1").status()).isEqualTo(IN_QUEUE);
    }

    @Test
    void notificationsCanBeMarkedRead() {
        leaves.mark("vikram", TODAY, null);
        leaves.mark("asha", TODAY, null);
        assertThatThrownBy(() -> assign("globex", "G-1")).isInstanceOf(NoAvailableAgentException.class);
        assertThat(notifications.unread(ops.id())).isEqualTo(1);

        notifications.markAllRead(ops.id());

        assertThat(notifications.unread(ops.id())).isZero();
        assertThat(notifications.recent(ops.id())).singleElement().extracting(Notification::read).isEqualTo(true);
    }

    private List<String> messages(UserAccount who) {
        return notifications.recent(who.id()).stream().map(Notification::message).toList();
    }
}
