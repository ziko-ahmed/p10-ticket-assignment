package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.service.ClientService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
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
@RequestMapping("/clients")
public class ClientController {

    private final ClientService clients;

    public ClientController(ClientService clients) {
        this.clients = clients;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClientResponse create(@Valid @RequestBody CreateClientRequest body) {
        StrategyName strategy = body.strategy() == null
                ? StrategyName.ROUND_ROBIN
                : WireNames.parse(StrategyName.class, body.strategy(), "strategy");
        return ClientResponse.from(clients.create(body.id(), body.name(), strategy));
    }

    @GetMapping
    public List<ClientResponse> list() {
        return clients.listAll().stream().map(ClientResponse::from).toList();
    }

    @GetMapping("/{clientId}")
    public ClientResponse get(@PathVariable String clientId) {
        return ClientResponse.from(clients.get(clientId));
    }

    @PatchMapping("/{clientId}")
    @Transactional
    public ClientResponse update(@PathVariable String clientId, @Valid @RequestBody UpdateClientRequest body) {
        if (body.name() == null && body.strategy() == null && body.active() == null) {
            throw new InvalidRequestException("Send a name, a strategy or active");
        }
        if (body.strategy() != null) {
            clients.setStrategy(clientId, WireNames.parse(StrategyName.class, body.strategy(), "strategy"));
        }
        if (body.name() != null) {
            clients.rename(clientId, body.name());
        }
        if (body.active() != null) {
            clients.setActive(clientId, body.active());
        }
        return ClientResponse.from(clients.get(clientId));
    }

    /** Only for a client no ticket was ever sent for. */
    @DeleteMapping("/{clientId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String clientId) {
        clients.delete(clientId);
    }

    @PostMapping("/{clientId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public ClientResponse addMember(@PathVariable String clientId, @Valid @RequestBody AddMemberRequest body) {
        return ClientResponse.from(clients.addMember(clientId, body.agentId()));
    }

    @DeleteMapping("/{clientId}/members/{agentId}")
    public ClientResponse removeMember(@PathVariable String clientId, @PathVariable String agentId) {
        return ClientResponse.from(clients.removeMember(clientId, agentId));
    }
}
