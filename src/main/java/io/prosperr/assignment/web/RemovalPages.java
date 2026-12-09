package io.prosperr.assignment.web;

import io.prosperr.assignment.service.AgentService;
import io.prosperr.assignment.service.ClientService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Manager only: deactivating, reactivating and deleting clients and agents. */
@Controller
@RequestMapping("/admin")
public class RemovalPages {

    private final ClientService clients;
    private final AgentService agents;

    public RemovalPages(ClientService clients, AgentService agents) {
        this.clients = clients;
        this.agents = agents;
    }

    @PostMapping("/clients/{clientId}/deactivate")
    public String deactivateClient(@PathVariable String clientId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/clients/{clientId}",
                () -> clients.setActive(clientId, false).client().name() + " is deactivated and takes no new tickets");
    }

    @PostMapping("/clients/{clientId}/reactivate")
    public String reactivateClient(@PathVariable String clientId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/clients/{clientId}",
                () -> clients.setActive(clientId, true).client().name() + " takes tickets again");
    }

    @PostMapping("/clients/{clientId}/delete")
    public String deleteClient(@PathVariable String clientId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/clients", () -> "Deleted " + clients.delete(clientId).name());
    }

    @PostMapping("/agents/{agentId}/deactivate")
    public String deactivateAgent(@PathVariable String agentId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/agents/{agentId}", () -> {
            String moved = agents.setActive(agentId, false).note();
            return agents.get(agentId).name() + " is deactivated" + moved;
        });
    }

    @PostMapping("/agents/{agentId}/reactivate")
    public String reactivateAgent(@PathVariable String agentId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/agents/{agentId}", () -> {
            agents.setActive(agentId, true);
            return agents.get(agentId).name() + " is active again";
        });
    }

    @PostMapping("/agents/{agentId}/delete")
    public String deleteAgent(@PathVariable String agentId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/agents", () -> "Deleted " + agents.delete(agentId).name());
    }
}
