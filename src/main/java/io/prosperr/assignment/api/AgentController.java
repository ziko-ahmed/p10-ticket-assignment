package io.prosperr.assignment.api;

import io.prosperr.assignment.service.AgentService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/agents")
public class AgentController {

    private final AgentService agents;

    public AgentController(AgentService agents) {
        this.agents = agents;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentResponse create(@Valid @RequestBody CreateAgentRequest body) {
        Set<String> handles = body.ticketTypes() == null ? Set.of() : Set.copyOf(body.ticketTypes());
        return AgentResponse.from(agents.create(body.id(), body.name(), body.email(), handles));
    }

    @GetMapping
    public List<AgentResponse> list() {
        return agents.listAll().stream().map(AgentResponse::from).toList();
    }

    @GetMapping("/{agentId}")
    public AgentResponse get(@PathVariable String agentId) {
        return AgentResponse.from(agents.get(agentId));
    }

    /** Only for an agent who never had a ticket and has no login. */
    @DeleteMapping("/{agentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String agentId) {
        agents.delete(agentId);
    }

    @PatchMapping("/{agentId}")
    public AgentResponse update(@PathVariable String agentId, @Valid @RequestBody UpdateAgentRequest body) {
        Set<String> handles = body.ticketTypes() == null ? null : Set.copyOf(body.ticketTypes());
        return AgentResponse.from(agents.update(agentId, body.name(), body.email(), body.active(), handles));
    }
}
