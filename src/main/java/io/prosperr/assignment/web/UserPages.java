package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.AgentService;
import io.prosperr.assignment.service.UserService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Admin only: who can sign in, and as what. There's no public sign-up. */
@Controller
@RequestMapping("/admin/users")
public class UserPages {

    /** One row of the users table. {@code agent} is set for agent logins. */
    public record UserRow(UserAccount account, Agent agent, boolean canDelete) {}

    private final UserService users;
    private final AgentService agents;

    public UserPages(UserService users, AgentService agents) {
        this.users = users;
        this.agents = agents;
    }

    @GetMapping
    public String list(Model model) {
        List<UserAccount> accounts = users.listAll();
        Map<String, Agent> agentsById = agents.listAll().stream()
                .collect(Collectors.toMap(Agent::id, Function.identity()));
        Set<String> withLogin = accounts.stream()
                .map(UserAccount::agentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        model.addAttribute("rows", accounts.stream()
                .map(account -> new UserRow(
                        account,
                        agentsById.get(account.agentId()),
                        users.canDelete(account.id())))
                .toList());
        model.addAttribute("roles", Role.values());
        model.addAttribute("staffRoles", List.of(Role.ADMIN, Role.SUPERVISOR));
        model.addAttribute("agentsWithoutLogin", agentsById.values().stream()
                .filter(agent -> !withLogin.contains(agent.id()))
                .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                .toList());
        return "users";
    }

    @PostMapping
    public String create(
            @RequestParam String email,
            @RequestParam String name,
            @RequestParam Role role,
            @RequestParam(required = false) String agentId,
            @RequestParam String password,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/admin/users", () -> {
            UserAccount created = role == Role.AGENT
                    ? users.createAgentLogin(email, name, Flash.blankToNull(agentId), password)
                    : users.create(email, name, role, password);
            return created.name() + " can now sign in as " + created.email();
        });
    }

    @PostMapping("/{userId}")
    public String update(
            @PathVariable long userId,
            @RequestParam(required = false) String email,
            @RequestParam String name,
            @RequestParam Role role,
            @RequestParam(defaultValue = "false") boolean active,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/admin/users",
                () -> "Saved " + users.update(userId, email, name, role, active).name());
    }

    @PostMapping("/{userId}/delete")
    public String delete(
            @PathVariable long userId,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/admin/users", () -> {
            long me = CurrentUser.signedIn().id();
            return "Deleted the login for " + users.delete(me, userId).name();
        });
    }

    @PostMapping("/{userId}/password")
    public String setPassword(@PathVariable long userId, @RequestParam String password, RedirectAttributes flash) {
        return Flash.outcome(flash, "/admin/users", () -> {
            UserAccount account = users.setPassword(userId, password);
            return "New password set for " + account.name();
        });
    }
}
