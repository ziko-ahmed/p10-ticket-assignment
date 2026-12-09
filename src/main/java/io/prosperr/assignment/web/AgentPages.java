package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.TicketType;
import io.prosperr.assignment.service.AgentService;
import io.prosperr.assignment.service.ClientService;
import io.prosperr.assignment.service.ClientView;
import io.prosperr.assignment.service.LeaveService;
import io.prosperr.assignment.service.MarkedLeave;
import io.prosperr.assignment.service.TeamService;
import io.prosperr.assignment.service.TicketTypeService;
import io.prosperr.assignment.service.TodayService;
import io.prosperr.assignment.service.TodayView.MemberDay;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/ops")
public class AgentPages {

    private final AgentService agents;
    private final ClientService clients;
    private final LeaveService leaves;
    private final TicketTypeService ticketTypes;
    private final TeamService teams;
    private final TodayService today;
    private final Clock clock;

    public AgentPages(
            AgentService agents,
            ClientService clients,
            LeaveService leaves,
            TicketTypeService ticketTypes,
            TeamService teams,
            TodayService today,
            Clock clock) {
        this.agents = agents;
        this.clients = clients;
        this.leaves = leaves;
        this.ticketTypes = ticketTypes;
        this.teams = teams;
        this.today = today;
        this.clock = clock;
    }

    @GetMapping("/agents")
    public String list(Model model) {
        model.addAttribute("agents", agents.listAll());
        List<Team> all = teams.listAll();
        Map<String, String> teamOf = new HashMap<>();
        for (Agent agent : agents.listAll()) {
            String names = all.stream().filter(team -> team.has(agent.id())).map(Team::name)
                    .collect(Collectors.joining(", "));
            if (!names.isEmpty()) {
                teamOf.put(agent.id(), names);
            }
        }
        model.addAttribute("teamOf", teamOf);
        model.addAttribute("ticketTypes", activeTicketTypes());
        return "agents";
    }

    @PostMapping("/agents")
    public String create(
            @RequestParam String id,
            @RequestParam String name,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) Set<String> handles,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/agents", () -> {
            Agent created = agents.create(
                    id.strip(), name.strip(), Flash.blankToNull(email), Objects.requireNonNullElse(handles, Set.of()));
            return "Added " + created.name() + ". Add them to a client so they get tickets.";
        });
    }

    @GetMapping("/agents/{agentId}")
    public String agent(@PathVariable String agentId, Model model) {
        model.addAttribute("agent", agents.get(agentId));
        List<String> clientIds = clients.idsOf(agentId);
        List<Client> all = clients.listAll().stream().map(ClientView::client).toList();
        model.addAttribute("worksFor", all.stream().filter(client -> clientIds.contains(client.id())).toList());
        model.addAttribute("joinable", all.stream()
                .filter(client -> client.active() && !clientIds.contains(client.id()))
                .toList());
        model.addAttribute("canDelete", agents.canDelete(agentId));
        model.addAttribute("leaves", leaves.upcoming(agentId));
        model.addAttribute("ticketTypes", activeTicketTypes());
        model.addAttribute("todayDate", LocalDate.now(clock));
        model.addAttribute("lastIn", lastOneIn(agentId));
        List<Team> allTeams = teams.listAll();
        model.addAttribute("teams", allTeams);
        Map<String, List<String>> teamsFor = new HashMap<>();
        allTeams.stream().filter(team -> team.has(agentId)).forEach(team -> team.ticketTypes().forEach(type ->
                teamsFor.computeIfAbsent(type, key -> new ArrayList<>()).add(team.name())));
        model.addAttribute("teamsFor", teamsFor);
        model.addAttribute("skills", Agent.Skill.values());
        return "agent";
    }

    @PostMapping("/agents/{agentId}/teams")
    public String setTeams(
            @PathVariable String agentId,
            @RequestParam(required = false) List<Long> teamIds,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/agents/{agentId}", () -> {
            teams.setTeamsOf(agentId, Objects.requireNonNullElse(teamIds, List.of()));
            return teamIds == null || teamIds.isEmpty()
                    ? "No team now. Alerts about them go to the managers"
                    : "Saved. Their teams' leads hear about them first";
        });
    }

    /** One {@code skill.<type>} parameter per ticket type: SPECIALIST, HANDLES or NO. */
    @PostMapping("/agents/{agentId}/skills")
    public String setSkills(
            @PathVariable String agentId, @RequestParam Map<String, String> form, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/agents/{agentId}", () -> {
            Map<String, Agent.Skill> skills = new HashMap<>();
            form.forEach((key, value) -> {
                if (key.startsWith("skill.")) {
                    skills.put(key.substring("skill.".length()), Agent.Skill.valueOf(value));
                }
            });
            Agent updated = agents.setSkills(agentId, skills);
            return "Saved what " + updated.name() + " helps out with";
        });
    }

    @PostMapping("/agents/{agentId}")
    public String update(
            @PathVariable String agentId,
            @RequestParam String name,
            @RequestParam(required = false) String email,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/agents/{agentId}", () -> {
            Agent updated = agents.update(agentId, name.strip(), email == null ? "" : email.strip(), null, null);
            return "Saved " + updated.name();
        });
    }

    @PostMapping("/agents/{agentId}/clients")
    public String joinClient(@PathVariable String agentId, @RequestParam String clientId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/agents/{agentId}", () -> {
            ClientView view = clients.addMember(clientId, agentId);
            return agents.get(agentId).name() + " now gets tickets for " + view.client().name();
        });
    }

    @PostMapping("/agents/{agentId}/clients/{clientId}/remove")
    public String leaveClient(
            @PathVariable String agentId, @PathVariable String clientId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/agents/{agentId}", () -> {
            String moved = clients.removeMemberAndMove(clientId, agentId).note();
            return agents.get(agentId).name() + " no longer gets tickets for "
                    + clients.get(clientId).client().name() + moved;
        });
    }

    @PostMapping("/leaves/{leaveId}")
    public String changeLeave(
            @PathVariable long leaveId,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "FULL") DayPart part,
            @RequestParam(defaultValue = "/ops") String back,
            RedirectAttributes flash) {
        return Flash.outcome(flash, safe(back), () -> {
            MarkedLeave changed = leaves.change(leaveId, start, end, part);
            return "Leave is now " + changed.leave().label() + changed.movedNote();
        });
    }

    @PostMapping("/agents/{agentId}/leaves")
    public String markLeave(
            @PathVariable String agentId,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "FULL") DayPart part,
            @RequestParam(defaultValue = "/ops") String back,
            RedirectAttributes flash) {
        return Flash.outcome(flash, safe(back), () -> {
            MarkedLeave marked = leaves.markAndMove(agentId, start, end, part);
            return agents.get(agentId).name() + " is on leave " + marked.leave().label()
                    + " and gets no tickets then" + marked.movedNote();
        });
    }

    @PostMapping("/leaves/{leaveId}/end")
    public String endLeave(
            @PathVariable long leaveId, @RequestParam(defaultValue = "/ops") String back, RedirectAttributes flash) {
        return Flash.outcome(flash, safe(back), () -> {
            leaves.end(leaveId);
            return "Leave ended. They get tickets again from today";
        });
    }

    /** The clients that would have nobody available if this agent went on leave today (E7). */
    private List<String> lastOneIn(String agentId) {
        return today.today().clients().stream()
                .filter(day -> day.members().stream()
                        .filter(MemberDay::available)
                        .map(member -> member.agent().id())
                        .toList()
                        .equals(List.of(agentId)))
                .map(day -> day.client().name())
                .toList();
    }

    private List<TicketType> activeTicketTypes() {
        return ticketTypes.listAll().stream().filter(TicketType::active).toList();
    }

    /** Forms say where to go back to. Only pages inside /ops are allowed. */
    private static String safe(String back) {
        return back.equals("/ops") || back.startsWith("/ops/") ? back : "/ops";
    }
}
