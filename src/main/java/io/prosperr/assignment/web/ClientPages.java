package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.TicketType;
import io.prosperr.assignment.service.AgentService;
import io.prosperr.assignment.service.AssignmentService;
import io.prosperr.assignment.service.ClientService;
import io.prosperr.assignment.service.ClientView;
import io.prosperr.assignment.service.TicketTypeService;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/ops/clients")
public class ClientPages {

    private final ClientService clients;
    private final AgentService agents;

    private final AssignmentService assignments;
    private final TicketTypeService ticketTypes;

    public ClientPages(
            ClientService clients,
            AgentService agents,
            AssignmentService assignments,
            TicketTypeService ticketTypes) {
        this.clients = clients;
        this.agents = agents;
        this.assignments = assignments;
        this.ticketTypes = ticketTypes;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("clients", clients.listAll());
        model.addAttribute("strategies", StrategyName.values());
        return "clients";
    }

    @PostMapping
    public String create(
            @RequestParam String id,
            @RequestParam String name,
            @RequestParam StrategyName strategy,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/clients", () -> {
            ClientView created = clients.create(id.strip(), name.strip(), strategy);
            return "Added " + created.client().name() + ". Open it to add agents.";
        });
    }

    @GetMapping("/{clientId}")
    public String client(
            @PathVariable String clientId, @RequestParam(required = false) String preview, Model model) {
        ClientView view = clients.get(clientId);
        Set<String> members = view.members().stream().map(m -> m.agent().id()).collect(Collectors.toSet());
        model.addAttribute("view", view);
        model.addAttribute("ticketTypes", ticketTypes.listAll().stream().filter(TicketType::active).toList());
        if (preview != null && view.client().active()) {
            try {
                model.addAttribute("next", assignments.preview(clientId, preview));
            } catch (InvalidRequestException unknownType) {
                model.addAttribute("error", unknownType.getMessage());
            }
        }
        model.addAttribute("canDelete", clients.canDelete(clientId));
        model.addAttribute("strategies", StrategyName.values());
        model.addAttribute("addable", agents.listAll().stream()
                .filter(Agent::active)
                .filter(agent -> !members.contains(agent.id()))
                .toList());
        return "client";
    }

    @PostMapping("/{clientId}/name")
    public String rename(@PathVariable String clientId, @RequestParam String name, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/clients/{clientId}",
                () -> "Renamed to " + clients.rename(clientId, name).client().name());
    }

    @PostMapping("/{clientId}/strategy")
    public String changeStrategy(
            @PathVariable String clientId, @RequestParam StrategyName strategy, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/clients/{clientId}", () -> {
            clients.setStrategy(clientId, strategy);
            return "Now using " + strategy.label();
        });
    }

    @PostMapping("/{clientId}/members")
    public String addMember(@PathVariable String clientId, @RequestParam String agentId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/clients/{clientId}", () -> {
            clients.addMember(clientId, agentId);
            return agents.get(agentId).name() + " now gets this client's tickets";
        });
    }

    @PostMapping("/{clientId}/members/{agentId}/remove")
    public String removeMember(
            @PathVariable String clientId, @PathVariable String agentId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/clients/{clientId}", () -> {
            String moved = clients.removeMemberAndMove(clientId, agentId).note();
            return agents.get(agentId).name() + " no longer gets this client's tickets" + moved;
        });
    }
}
