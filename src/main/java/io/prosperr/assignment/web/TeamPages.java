package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.AgentService;
import io.prosperr.assignment.service.ClientService;
import io.prosperr.assignment.service.ClientView;
import io.prosperr.assignment.service.TeamService;
import io.prosperr.assignment.service.TicketTypeService;
import io.prosperr.assignment.service.UserService;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Teams: who's in each, who leads it, who manages it, and what it covers. Deleting a team is manager-only. */
@Controller
public class TeamPages {

    /** A team with its people's names filled in, for the page. {@code scope} is "Every ticket" or similar. */
    public record TeamRow(Team team, List<Agent> agents, List<UserAccount> leads, List<UserAccount> managers,
            String scope) {}

    private final TeamService teams;
    private final AgentService agents;
    private final UserService users;
    private final TicketTypeService ticketTypes;
    private final ClientService clients;

    public TeamPages(
            TeamService teams,
            AgentService agents,
            UserService users,
            TicketTypeService ticketTypes,
            ClientService clients) {
        this.teams = teams;
        this.agents = agents;
        this.users = users;
        this.ticketTypes = ticketTypes;
        this.clients = clients;
    }

    @GetMapping("/ops/teams")
    public String teams(Model model) {
        List<Agent> everyone = agents.listAll();
        Map<String, Agent> agentsById = everyone.stream().collect(Collectors.toMap(Agent::id, Function.identity()));
        Map<Long, UserAccount> people = users.listAll().stream()
                .collect(Collectors.toMap(UserAccount::id, Function.identity()));
        Map<String, String> typeNames = ticketTypes.listAll().stream()
                .collect(Collectors.toMap(type -> type.code(), type -> type.name()));
        Map<String, String> clientNames = clients.listAll().stream().map(ClientView::client)
                .collect(Collectors.toMap(client -> client.id(), client -> client.name()));
        List<Team> all = teams.listAll();
        model.addAttribute("teams", all.stream().map(team -> new TeamRow(
                team,
                pick(team.agentIds(), agentsById).stream()
                        .sorted((a, b) -> a.name().compareToIgnoreCase(b.name())).toList(),
                pick(team.leadIds(), people),
                pick(team.managerIds(), people),
                scope(team, typeNames, clientNames))).toList());
        Set<String> inTeam = new HashSet<>();
        all.forEach(team -> inTeam.addAll(team.agentIds()));
        model.addAttribute("noTeam", everyone.stream().filter(agent -> !inTeam.contains(agent.id())).toList());
        model.addAttribute("agents", everyone);
        model.addAttribute("supervisors", users.supervisors());
        model.addAttribute("managers", users.managers());
        model.addAttribute("ticketTypes", ticketTypes.listAll());
        model.addAttribute("clients", clients.listAll().stream().map(ClientView::client).toList());
        return "teams";
    }

    @PostMapping("/ops/teams")
    public String create(@RequestParam String name, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/teams", () ->
                "Added " + teams.create(name).name() + ". Open Edit to add its people.");
    }

    @PostMapping("/ops/teams/{teamId}")
    public String update(
            @PathVariable long teamId,
            @RequestParam String name,
            @RequestParam(required = false) List<String> agentIds,
            @RequestParam(required = false) List<Long> leadIds,
            @RequestParam(required = false) List<Long> managerIds,
            @RequestParam(required = false) List<String> ticketTypes,
            @RequestParam(required = false) List<String> clientIds,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/teams", () -> "Saved " + teams.update(teamId, name,
                set(agentIds), set(leadIds), set(managerIds), set(ticketTypes), set(clientIds)).name());
    }

    @PostMapping("/admin/teams/{teamId}/delete")
    public String delete(@PathVariable long teamId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/teams", () ->
                "Deleted " + teams.delete(teamId).name() + ". Its people and tickets are unchanged");
    }

    private static <K, V> List<V> pick(Collection<K> ids, Map<K, V> byId) {
        return ids.stream().map(byId::get).filter(Objects::nonNull).toList();
    }

    private static <T> Set<T> set(List<T> values) {
        return values == null ? Set.of() : Set.copyOf(values);
    }

    private static String scope(Team team, Map<String, String> typeNames, Map<String, String> clientNames) {
        String types = team.ticketTypes().isEmpty() ? "any ticket type (no specialty)"
                : team.ticketTypes().stream().map(code -> typeNames.getOrDefault(code, code)).sorted()
                        .collect(Collectors.joining(", "));
        String forClients = team.clientIds().isEmpty() ? "every client"
                : team.clientIds().stream().map(id -> clientNames.getOrDefault(id, id)).sorted()
                        .collect(Collectors.joining(", "));
        return "Handles " + types + ", for " + forClients;
    }
}
