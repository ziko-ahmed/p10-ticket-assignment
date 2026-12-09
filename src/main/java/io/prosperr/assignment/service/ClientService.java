package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.Slug;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.ClientRepository;
import io.prosperr.assignment.domain.port.TicketRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ClientService {

    private final ClientRepository clients;
    private final AgentRepository agents;
    private final TicketRepository tickets;
    private final TicketMoves moves;
    private final Clock clock;

    public ClientService(
            ClientRepository clients,
            AgentRepository agents,
            TicketRepository tickets,
            TicketMoves moves,
            Clock clock) {
        this.clients = clients;
        this.agents = agents;
        this.tickets = tickets;
        this.moves = moves;
        this.clock = clock;
    }

    public ClientView create(String clientId, String name, StrategyName strategy) {
        Slug.require(clientId, "Client");
        if (clients.get(clientId).isPresent()) {
            throw new AlreadyExistsException("Client '" + clientId + "' already exists");
        }
        Client client = new Client(clientId, name, strategy);
        clients.add(client, Instant.now(clock));
        return new ClientView(client, List.of());
    }

    @Transactional(readOnly = true)
    public List<ClientView> listAll() {
        return clients.listAll().stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public ClientView get(String clientId) {
        return view(require(clientId));
    }

    public ClientView setStrategy(String clientId, StrategyName strategy) {
        Client client = require(clientId);
        clients.setStrategy(clientId, strategy);
        return view(client.withStrategy(strategy));
    }

    /** The name only: the ID is what the main app sends, so it never changes. */
    public ClientView rename(String clientId, String name) {
        Client client = require(clientId);
        if (name == null || name.isBlank() || name.strip().length() > 100) {
            throw new InvalidRequestException("A name of up to 100 characters is required");
        }
        Client renamed = new Client(clientId, name.strip(), client.strategy(), client.active());
        clients.update(renamed);
        return view(renamed);
    }

    /** Deactivating is refused while the client has open tickets, the Queue included. */
    public ClientView setActive(String clientId, boolean active) {
        Client client = lock(clientId);
        if (client.active() && !active) {
            long open = openTickets(clientId);
            if (open > 0) {
                throw new InvalidRequestException(client.name() + " still has " + open
                        + (open == 1 ? " open ticket" : " open tickets") + ". Finish them first");
            }
        }
        Client updated = new Client(clientId, client.name(), client.strategy(), active);
        clients.update(updated);
        return view(updated);
    }

    /** Whether the client can be deleted for good: no ticket was ever sent for it. */
    @Transactional(readOnly = true)
    public boolean canDelete(String clientId) {
        return !clients.hasHistory(clientId);
    }

    public Client delete(String clientId) {
        Client client = lock(clientId);
        if (clients.hasHistory(clientId)) {
            throw new InvalidRequestException(
                    client.name() + " has tickets in the log, so it can't be deleted. Deactivate it instead");
        }
        clients.delete(clientId);
        return client;
    }

    public ClientView addMember(String clientId, String agentId) {
        Client client = require(clientId);
        if (!client.active()) {
            throw new InvalidRequestException(client.name() + " is deactivated");
        }
        Agent agent = agents.get(agentId).orElseThrow(() -> NotFoundException.of("Agent", agentId));
        if (!agent.active()) {
            throw new InvalidRequestException(agent.name() + " is deactivated");
        }
        Optional<Member> member = clients.findMember(clientId, agentId);
        if (member.isPresent() && member.get().active()) {
            throw new AlreadyExistsException(agent.name() + " already works for " + client.name());
        }
        if (clients.clientIdsOf(List.of(agentId)).isEmpty()) {
            agents.markBack(agentId, Instant.now(clock));
        }
        clients.addMember(clientId, agentId, Instant.now(clock));
        return view(client);
    }

    public ClientView removeMember(String clientId, String agentId) {
        removeMemberAndMove(clientId, agentId);
        return view(require(clientId));
    }

    /** Their not-started tickets for this client go to someone else; started ones stay with them. */
    public TicketMoves.Moved removeMemberAndMove(String clientId, String agentId) {
        Client client = require(clientId);
        boolean isMember = clients.findMember(clientId, agentId).map(Member::active).orElse(false);
        if (!isMember) {
            throw new NotFoundException("'" + agentId + "' doesn't work for " + client.name());
        }
        clients.removeMember(clientId, agentId);
        String name = agents.get(agentId).map(Agent::name).orElse(agentId);
        return moves.moveNotStarted(agentId, clientId, "re-assigned: " + name + " was removed from " + client.name());
    }

    /** The ids of the clients this agent works for. */
    @Transactional(readOnly = true)
    public List<String> idsOf(String agentId) {
        return clients.clientIdsOf(List.of(agentId));
    }

    private long openTickets(String clientId) {
        return tickets.current(Instant.now(clock)).stream()
                .filter(ticket -> ticket.clientId().equals(clientId) && ticket.status().isOpen())
                .count();
    }

    private Client lock(String clientId) {
        return clients.getForUpdate(clientId).orElseThrow(() -> NotFoundException.of("Client", clientId));
    }

    private Client require(String clientId) {
        return clients.get(clientId).orElseThrow(() -> NotFoundException.of("Client", clientId));
    }

    private ClientView view(Client client) {
        return new ClientView(client, clients.members(client.id()));
    }
}
