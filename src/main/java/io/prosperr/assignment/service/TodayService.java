package io.prosperr.assignment.service;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.AssignmentStatus;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.TimeWindow;
import io.prosperr.assignment.domain.port.AssignmentRepository;
import io.prosperr.assignment.domain.port.ClientRepository;
import io.prosperr.assignment.service.TodayView.ClientDay;
import io.prosperr.assignment.service.TodayView.MemberDay;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TodayService {

    private final ClientRepository clients;
    private final AwayNow away;
    private final AssignmentRepository assignments;
    private final Clock clock;

    public TodayService(
            ClientRepository clients, AwayNow away, AssignmentRepository assignments, Clock clock) {
        this.clients = clients;
        this.away = away;
        this.assignments = assignments;
        this.clock = clock;
    }

    public TodayView today() {
        LocalDate today = LocalDate.now(clock);
        List<Client> all = clients.listAll().stream().filter(Client::active).toList();
        Map<String, List<Member>> members = all.stream().collect(toMap(Client::id, c -> clients.members(c.id())));
        Set<String> agentIds = members.values().stream()
                .flatMap(List::stream)
                .map(member -> member.agent().id())
                .collect(toSet());
        Map<String, Leave> onLeave = away.of(agentIds).stream()
                .collect(toMap(Leave::agentId, leave -> leave, (first, second) -> first));

        List<Assignment> todays = assignments.search(null, null, TimeWindow.ofDay(today, clock.getZone()));
        List<Assignment> assigned = todays.stream().filter(a -> a.status() == AssignmentStatus.ASSIGNED).toList();
        Map<String, Long> perAgent = assigned.stream().collect(groupingBy(Assignment::agentId, counting()));
        Map<String, Map<String, Long>> perClient = assigned.stream()
                .collect(groupingBy(Assignment::clientId, groupingBy(Assignment::agentId, counting())));
        Map<String, Long> noAgent = todays.stream()
                .filter(a -> a.status() == AssignmentStatus.NO_AGENT)
                .collect(groupingBy(Assignment::clientId, counting()));

        List<ClientDay> days = all.stream()
                .map(client -> new ClientDay(
                        client,
                        members.get(client.id()).stream()
                                .map(member -> new MemberDay(
                                        member.agent(),
                                        onLeave.get(member.agent().id()),
                                        perClient.getOrDefault(client.id(), Map.of())
                                                .getOrDefault(member.agent().id(), 0L),
                                        perAgent.getOrDefault(member.agent().id(), 0L)))
                                .toList(),
                        noAgent.getOrDefault(client.id(), 0L)))
                .toList();
        return new TodayView(today, days);
    }
}
