package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.AssignmentStatus;
import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.domain.port.LeaveRepository;
import io.prosperr.assignment.service.DashboardView.Bar;
import io.prosperr.assignment.service.DashboardView.DayRow;
import io.prosperr.assignment.service.DashboardView.Headline;
import io.prosperr.assignment.service.DashboardView.LeaveRow;
import io.prosperr.assignment.service.DashboardView.LeaveWeek;
import io.prosperr.assignment.service.DashboardView.PerDay;
import io.prosperr.assignment.service.DashboardView.Team;
import io.prosperr.assignment.service.QueueView.AgentLoad;
import io.prosperr.assignment.service.QueueView.Handover;
import io.prosperr.assignment.service.QueueView.Waiting;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the dashboard from the pieces other pages already use, plus load, leave this week and teams. */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    private static final int WEEK = 7;

    private final TodayService today;
    private final QueueService queue;
    private final AssignmentService assignments;
    private final AgentService agents;
    private final UserService users;
    private final TeamService teamService;
    private final LeaveRepository leaves;
    private final AwayNow away;
    private final Clock clock;

    public DashboardService(
            TodayService today,
            QueueService queue,
            AssignmentService assignments,
            AgentService agents,
            UserService users,
            TeamService teamService,
            LeaveRepository leaves,
            AwayNow away,
            Clock clock) {
        this.today = today;
        this.queue = queue;
        this.assignments = assignments;
        this.agents = agents;
        this.users = users;
        this.teamService = teamService;
        this.leaves = leaves;
        this.away = away;
        this.clock = clock;
    }

    public DashboardView view(UserAccount me) {
        LocalDate date = LocalDate.now(clock);
        TodayView coverage = today.today();
        QueueView work = queue.view(me);
        List<Agent> people = agents.listAll().stream().filter(Agent::active).toList();
        Set<String> offToday = away.of(people.stream().map(Agent::id).toList()).stream()
                .map(Leave::agentId)
                .collect(Collectors.toSet());

        List<Assignment> log = assignments.list(null, null, date);
        Headline headline = new Headline(
                log.stream().map(Assignment::ticketId).distinct().count(),
                work.waiting().size(),
                (int) (work.waiting().stream().filter(QueueView.Waiting::overdue).count()
                        + work.handovers().stream().filter(QueueView.Handover::overdue).count()),
                work.handovers().size(),
                people.size() - offToday.size(),
                offToday.size());

        return new DashboardView(
                date, headline, coverage.clients(), load(people, log, offToday), week(people, date), teams(work),
                perDay(people, date), work);
    }

    private static List<Bar> load(List<Agent> people, List<Assignment> log, Set<String> offToday) {
        Map<String, Long> perAgent = log.stream()
                .filter(assignment -> assignment.status() == AssignmentStatus.ASSIGNED)
                .collect(Collectors.groupingBy(Assignment::agentId, Collectors.counting()));
        long busiest = perAgent.values().stream().mapToLong(Long::longValue).max().orElse(0);
        return people.stream()
                .map(agent -> {
                    long tickets = perAgent.getOrDefault(agent.id(), 0L);
                    int percent = busiest == 0 ? 0 : (int) Math.round(100.0 * tickets / busiest);
                    return new Bar(agent, tickets, percent, offToday.contains(agent.id()));
                })
                .toList();
    }

    private LeaveWeek week(List<Agent> people, LocalDate from) {
        List<LocalDate> days = IntStream.range(0, WEEK).mapToObj(from::plusDays).toList();
        List<String> ids = people.stream().map(Agent::id).toList();
        List<Map<String, DayPart>> offByDay = days.stream()
                .map(day -> leaves.onDay(ids, day).stream()
                        .collect(Collectors.toMap(Leave::agentId, Leave::part, (first, second) -> DayPart.FULL)))
                .toList();
        List<LeaveRow> rows = people.stream()
                .map(agent -> new LeaveRow(agent, offByDay.stream()
                        .map(off -> Optional.ofNullable(off.get(agent.id())))
                        .toList()))
                .filter(row -> row.off().stream().anyMatch(Optional::isPresent))
                .toList();
        return new LeaveWeek(days, rows);
    }

    private PerDay perDay(List<Agent> people, LocalDate today) {
        List<LocalDate> days = IntStream.range(0, WEEK).mapToObj(back -> today.minusDays(WEEK - 1 - back)).toList();
        List<Map<String, Long>> perAgentByDay = days.stream()
                .map(day -> assignments.list(null, null, day).stream()
                        .filter(assignment -> assignment.status() == AssignmentStatus.ASSIGNED)
                        .collect(Collectors.groupingBy(Assignment::agentId, Collectors.counting())))
                .toList();
        List<DayRow> rows = people.stream()
                .map(agent -> {
                    List<Long> tickets = perAgentByDay.stream()
                            .map(counts -> counts.getOrDefault(agent.id(), 0L))
                            .toList();
                    return new DayRow(agent, tickets, tickets.stream().mapToLong(Long::longValue).sum());
                })
                .toList();
        return new PerDay(days, rows);
    }

    private List<Team> teams(QueueView work) {
        Map<Long, String> names = users.listAll().stream()
                .collect(Collectors.toMap(UserAccount::id, UserAccount::name));
        List<io.prosperr.assignment.domain.Team> all = teamService.listAll();
        List<Team> teams = new ArrayList<>();
        for (io.prosperr.assignment.domain.Team team : all) {
            String leads = team.leadIds().stream().map(names::get).filter(Objects::nonNull).sorted()
                    .collect(Collectors.joining(", "));
            teams.add(new Team(team.name(), leads, work.workload().stream()
                    .filter(load -> team.has(load.agent().id()))
                    .toList()));
        }
        List<AgentLoad> noTeam = work.workload().stream()
                .filter(load -> all.stream().noneMatch(team -> team.has(load.agent().id())))
                .toList();
        if (!noTeam.isEmpty()) {
            teams.add(new Team(null, "", noTeam));
        }
        return teams;
    }
}
