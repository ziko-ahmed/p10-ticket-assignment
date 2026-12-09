package io.prosperr.assignment.service;

import static io.prosperr.assignment.support.TestTimes.MONDAY_10AM;
import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;

import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.DashboardView.Bar;
import io.prosperr.assignment.service.DashboardView.DayRow;
import io.prosperr.assignment.service.DashboardView.PerDay;
import io.prosperr.assignment.service.DashboardView.Team;
import io.prosperr.assignment.support.IntegrationTest;
import io.prosperr.assignment.support.Teams;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The demo company: Acme (round-robin) Asha, Ravi, Neha; Globex (least loaded) Vikram, Asha; Initech (least
 * loaded) Ravi, Vikram. Mira manages; Sam leads Asha and Ravi, Gita leads Neha and Vikram.
 */
class DashboardServiceTest extends IntegrationTest {

    @Autowired
    private TeamService teamService;

    @Autowired
    private DashboardService dashboard;

    @Autowired
    private AssignmentService assignments;

    @Autowired
    private AgentService agents;

    @Autowired
    private ClientService clients;

    @Autowired
    private LeaveService leaves;

    @Autowired
    private UserService users;

    private UserAccount sam;
    private io.prosperr.assignment.domain.Team gitas;

    @BeforeEach
    void company() {
        for (String id : List.of("asha", "ravi", "neha", "vikram")) {
            agents.create(id, Character.toUpperCase(id.charAt(0)) + id.substring(1), null, Set.of());
        }
        clients.create("acme", "Acme", StrategyName.ROUND_ROBIN);
        clients.create("globex", "Globex", StrategyName.LEAST_LOADED);
        clients.create("initech", "Initech", StrategyName.LEAST_LOADED);
        List.of("asha", "ravi", "neha").forEach(id -> clients.addMember("acme", id));
        List.of("vikram", "asha").forEach(id -> clients.addMember("globex", id));
        List.of("ravi", "vikram").forEach(id -> clients.addMember("initech", id));
        users.create("mira@example.com", "Mira", Role.ADMIN, "mira-pass-123");
        sam = users.create("sam@example.com", "Sam", Role.SUPERVISOR, "sam-pass-123");
        UserAccount gita = users.create("gita@example.com", "Gita", Role.SUPERVISOR, "gita-pass-123");
        Teams.team(teamService, "Sam's team", sam.id(), null, "asha", "ravi");
        gitas = Teams.team(teamService, "Gita's team", gita.id(), null, "neha", "vikram");
    }

    private String assign(String clientId, String ticketId) {
        return assignments.assign(new TicketRequest(clientId, ticketId, "claim")).agentId();
    }

    @Test
    void onePageShowsNumbersLoadLeaveAndTeams() {
        assign("acme", "A-1");
        assign("acme", "A-2");
        assign("acme", "A-3");
        assign("globex", "G-1");
        leaves.mark("vikram", TODAY.plusDays(2), TODAY.plusDays(3));
        leaves.mark("neha", TODAY, null);
        leaves.mark("asha", TODAY, null);

        DashboardView view = dashboard.view(sam);

        assertThat(view.date()).isEqualTo(TODAY);
        assertThat(view.headline().agentsIn()).isEqualTo(2);
        assertThat(view.headline().agentsOff()).isEqualTo(2);
        assertThat(view.headline().ticketsToday()).isEqualTo(4);
        assertThat(view.clients()).extracting(day -> day.client().name())
                .containsExactly("Acme", "Globex", "Initech");

        Bar busiest = view.load().stream().filter(bar -> bar.percent() == 100).findFirst().orElseThrow();
        assertThat(busiest.tickets()).isPositive();
        assertThat(view.load()).filteredOn(Bar::onLeave).extracting(bar -> bar.agent().id())
                .containsExactlyInAnyOrder("asha", "neha");

        assertThat(view.week().days()).hasSize(7).first().isEqualTo(TODAY);
        assertThat(view.week().rows()).extracting(row -> row.agent().id())
                .containsExactlyInAnyOrder("asha", "neha", "vikram");
        assertThat(view.week().rows()).filteredOn(row -> row.agent().id().equals("vikram")).singleElement()
                .satisfies(row -> assertThat(row.off()).extracting(Optional::isPresent)
                        .containsExactly(false, false, true, true, false, false, false));

        assertThat(view.perDay().days()).hasSize(7).last().isEqualTo(TODAY);
        DashboardView.DayRow ashaWeek = view.perDay().rows().stream()
                .filter(row -> row.agent().id().equals("asha")).findFirst().orElseThrow();
        assertThat(ashaWeek.tickets().subList(0, 6)).containsOnly(0L);
        assertThat(ashaWeek.total()).isEqualTo(ashaWeek.tickets().getLast());
        assertThat(view.perDay().rows()).extracting(DashboardView.DayRow::total)
                .containsExactlyElementsOf(view.load().stream().map(Bar::tickets).toList());

        assertThat(view.teams()).extracting(Team::name).containsExactly("Gita's team", "Sam's team");
        Team sams = view.teams().get(1);
        assertThat(sams.agents()).extracting(load -> load.agent().id()).containsExactly("asha", "ravi");
        assertThat(sams.agentsIn()).isEqualTo(1);
    }

    @Test
    void anAgentInTwoTeamsShowsInBoth() {
        teamService.addAgent(gitas.id(), "asha");

        assertThat(dashboard.view(sam).teams())
                .filteredOn(team -> team.agents().stream().anyMatch(load -> load.agent().id().equals("asha")))
                .extracting(Team::name).containsExactly("Gita's team", "Sam's team");
    }

    @Test
    void ticketsPerDayCoverTheLastSevenDays() {
        clock.moveTo(MONDAY_10AM.minus(Duration.ofDays(2)));
        assign("initech", "I-1");
        assign("initech", "I-2");
        clock.moveTo(MONDAY_10AM.minus(Duration.ofDays(8)));
        assign("initech", "I-0");
        clock.moveTo(MONDAY_10AM);
        assign("initech", "I-3");

        DashboardView.PerDay perDay = dashboard.view(sam).perDay();

        assertThat(perDay.days()).containsExactly(TODAY.minusDays(6), TODAY.minusDays(5), TODAY.minusDays(4),
                TODAY.minusDays(3), TODAY.minusDays(2), TODAY.minusDays(1), TODAY);
        List<Long> perColumn = IntStream.range(0, 7)
                .mapToObj(day -> perDay.rows().stream().mapToLong(row -> row.tickets().get(day)).sum())
                .toList();
        assertThat(perColumn).containsExactly(0L, 0L, 0L, 0L, 2L, 0L, 1L);
        assertThat(perDay.rows()).extracting(DashboardView.DayRow::total).containsOnly(0L, 1L, 2L)
                .satisfies(totals -> assertThat(totals.stream().mapToLong(Long::longValue).sum()).isEqualTo(3));
    }

    @Test
    void aMovedTicketCountsForItsNewOwnerOnly() {
        assertThat(assign("acme", "A-1")).isEqualTo("asha");
        leaves.mark("asha", TODAY, null);

        DashboardView view = dashboard.view(sam);

        assertThat(view.headline().ticketsToday()).isEqualTo(1);
        assertThat(view.load()).filteredOn(bar -> bar.tickets() > 0).singleElement()
                .satisfies(bar -> assertThat(bar.agent().id()).isNotEqualTo("asha"));
    }

    @Test
    void agentsWithNoTeamAreListedSeparately() {
        teamService.removeAgent(gitas.id(), "neha");

        List<Team> teams = dashboard.view(sam).teams();

        assertThat(teams.getLast().name()).isNull();
        assertThat(teams.getLast().agents()).extracting(load -> load.agent().id()).containsExactly("neha");
    }
}
