package io.prosperr.assignment.service;

import static io.prosperr.assignment.domain.TicketStatus.IN_PROGRESS;
import static io.prosperr.assignment.domain.TicketStatus.RESOLVED;
import static io.prosperr.assignment.support.TestTimes.MONDAY_10AM;
import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.domain.NoAvailableAgentException;
import io.prosperr.assignment.domain.Priority;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.Ticket.About;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.TeamBoard.Card;
import io.prosperr.assignment.service.TeamBoard.Lane;
import io.prosperr.assignment.support.IntegrationTest;
import io.prosperr.assignment.support.Teams;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The supervisors' board, on the demo company: Acme (Asha, Ravi, Neha), Globex (Vikram, Asha). Sam leads Asha and
 * Ravi, Gita leads Vikram; Neha has no team. Mira is the manager.
 */
class TeamBoardServiceTest extends IntegrationTest {

    @Autowired
    private TeamService teamService;

    @Autowired
    private TeamBoardService board;

    @Autowired
    private AssignmentService assignments;

    @Autowired
    private TicketService tickets;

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
    void company() {
        for (String id : List.of("asha", "ravi", "neha", "vikram")) {
            agents.create(id, Character.toUpperCase(id.charAt(0)) + id.substring(1), null, Set.of());
        }
        clients.create("acme", "Acme", StrategyName.ROUND_ROBIN);
        clients.create("globex", "Globex", StrategyName.ROUND_ROBIN);
        List.of("asha", "ravi", "neha").forEach(id -> clients.addMember("acme", id));
        List.of("vikram", "asha").forEach(id -> clients.addMember("globex", id));
        mira = users.create("mira@example.com", "Mira", Role.ADMIN, "mira-pass-123");
        sam = users.create("sam@example.com", "Sam", Role.SUPERVISOR, "sam-pass-123");
        UserAccount gita = users.create("gita@example.com", "Gita", Role.SUPERVISOR, "gita-pass-123");
        Teams.team(teamService, "Sam's team", sam.id(), null, "asha", "ravi");
        Teams.team(teamService, "Gita's team", gita.id(), null, "vikram");
    }

    private String assign(String clientId, String ticketId, Priority priority) {
        return assignments.assign(new TicketRequest(clientId, ticketId, "claim",
                new Ticket.About("Subject " + ticketId, null, null, priority))).agentId();
    }

    private static List<String> ids(Lane lane) {
        return lane.cards().stream().map(card -> card.ticket().id()).toList();
    }

    private static Lane lane(TeamBoard view, String key) {
        return view.lanes().stream().filter(lane -> lane.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void everyTicketInItsColumnWithWhoHasIt() {
        assertThat(assign("acme", "A-1", null)).isEqualTo("asha");
        assertThat(assign("acme", "A-2", null)).isEqualTo("ravi");
        assertThat(assign("acme", "A-3", Priority.URGENT)).isEqualTo("neha");
        tickets.changeOwnStatus("ravi", "A-2", IN_PROGRESS);

        TeamBoard view = board.view(mira, null, null, null);

        assertThat(view.filter().team()).isEqualTo("all");
        assertThat(view.lanes()).extracting(Lane::key)
                .containsExactly("QUEUE", "ASSIGNED", "IN_PROGRESS", "WAITING_ON_CUSTOMER", "RESOLVED");
        assertThat(ids(lane(view, "ASSIGNED"))).containsExactly("A-3", "A-1");
        Card ravis = lane(view, "IN_PROGRESS").cards().getFirst();
        assertThat(ravis.agent().name()).isEqualTo("Ravi");
        assertThat(ravis.teamName()).isEqualTo("Sam's team");
        assertThat(lane(view, "ASSIGNED").cards().getFirst().teamName()).isNull();
        assertThat(view.shown()).isEqualTo(3);
    }

    @Test
    void aSupervisorStartsOnTheirOwnTeam() {
        assign("acme", "A-1", null);
        assign("acme", "A-2", null);
        assign("acme", "A-3", null);
        assign("globex", "G-1", null);

        TeamBoard sams = board.view(sam, null, null, null);

        assertThat(sams.filter().team()).isEqualTo("mine");
        assertThat(ids(lane(sams, "ASSIGNED"))).containsExactlyInAnyOrder("A-1", "A-2");
        assertThat(board.view(sam, "all", null, null).shown()).isEqualTo(4);
        assertThat(ids(lane(board.view(sam, "none", null, null), "ASSIGNED"))).containsExactly("A-3");
    }

    @Test
    void filtersByAgentAndClient() {
        assign("acme", "A-1", null);
        assign("acme", "A-2", null);
        assign("globex", "G-1", null);
        assign("globex", "G-2", null);

        assertThat(ids(lane(board.view(mira, "all", "asha", null), "ASSIGNED")))
                .containsExactlyInAnyOrder("A-1", "G-2");
        assertThat(ids(lane(board.view(mira, "all", null, "globex"), "ASSIGNED")))
                .containsExactlyInAnyOrder("G-1", "G-2");
        assertThat(board.view(mira, "all", "asha", "acme").shown()).isEqualTo(1);
    }

    @Test
    void theQueueComesFirstAndShowsForTheTeamsThatWorkForThatClient() {
        leaves.mark("vikram", TODAY, null);
        leaves.mark("asha", TODAY, null);
        assertThatThrownBy(() -> assign("globex", "G-1", null)).isInstanceOf(NoAvailableAgentException.class);

        Card waiting = lane(board.view(sam, null, null, null), "QUEUE").cards().getFirst();
        assertThat(waiting.agent()).isNull();
        assertThat(waiting.overdue()).isFalse();
        assertThat(lane(board.view(sam, "none", null, null), "QUEUE").cards()).isEmpty();
        assertThat(lane(board.view(mira, "all", "ravi", null), "QUEUE").cards()).isEmpty();

        clock.moveTo(MONDAY_10AM.plus(Duration.ofMinutes(20)));
        assertThat(lane(board.view(mira, null, null, null), "QUEUE").cards().getFirst().overdue()).isTrue();
    }

    @Test
    void resolvedShowsOnlyWhatWasFinishedToday() {
        clock.moveTo(MONDAY_10AM.minus(Duration.ofDays(1)));
        assign("acme", "A-0", null);
        tickets.changeOwnStatus("asha", "A-0", IN_PROGRESS);
        tickets.changeOwnStatus("asha", "A-0", RESOLVED);
        clock.moveTo(MONDAY_10AM);
        assign("acme", "A-1", null);
        tickets.changeOwnStatus("ravi", "A-1", IN_PROGRESS);
        tickets.changeOwnStatus("ravi", "A-1", RESOLVED);

        assertThat(ids(lane(board.view(mira, null, null, null), "RESOLVED"))).containsExactly("A-1");
    }
}
