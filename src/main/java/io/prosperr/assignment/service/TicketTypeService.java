package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.Slug;
import io.prosperr.assignment.domain.TicketType;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.TicketTypeRepository;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TicketTypeService {

    private final TicketTypeRepository ticketTypes;
    private final AgentRepository agents;

    public TicketTypeService(TicketTypeRepository ticketTypes, AgentRepository agents) {
        this.ticketTypes = ticketTypes;
        this.agents = agents;
    }

    public TicketType create(String code, String name, int weight) {
        Slug.require(code, "Ticket type");
        if (ticketTypes.get(code).isPresent()) {
            throw new AlreadyExistsException("Ticket type '" + code + "' already exists");
        }
        TicketType ticketType = new TicketType(code, name, weight);
        ticketTypes.add(ticketType);
        return ticketType;
    }

    @Transactional(readOnly = true)
    public List<TicketType> listAll() {
        return ticketTypes.listAll();
    }

    /** Whether it can be deleted for good: not the default, never used, and no agent has it ticked. */
    @Transactional(readOnly = true)
    public boolean canDelete(String code) {
        return !TicketType.DEFAULT_CODE.equals(code) && !ticketTypes.isUsed(code) && handledBy(code).isEmpty();
    }

    public TicketType delete(String code) {
        TicketType ticketType = ticketTypes.get(code)
                .orElseThrow(() -> NotFoundException.of("Ticket type", code));
        if (TicketType.DEFAULT_CODE.equals(code)) {
            throw new InvalidRequestException("'" + code + "' is the default type and can't be deleted");
        }
        if (ticketTypes.isUsed(code)) {
            throw new InvalidRequestException(
                    ticketType.name() + " has tickets in the log, so it can't be deleted. Turn it off instead");
        }
        List<String> handlers = handledBy(code);
        if (!handlers.isEmpty()) {
            // Deleting it would leave an agent with nothing ticked, which means "every type".
            throw new InvalidRequestException(
                    String.join(", ", handlers) + " handle " + ticketType.name() + ". Untick it for them first");
        }
        ticketTypes.delete(code);
        return ticketType;
    }

    private List<String> handledBy(String code) {
        return agents.listAll().stream()
                .filter(agent -> agent.ticketTypes().contains(code))
                .map(Agent::name)
                .toList();
    }

    /** Null fields are left as they are. */
    public TicketType update(String code, String name, Integer weight, Boolean active) {
        if (TicketType.DEFAULT_CODE.equals(code) && Boolean.FALSE.equals(active)) {
            throw new InvalidRequestException(
                    "'" + TicketType.DEFAULT_CODE + "' is the default type and can't be turned off");
        }
        TicketType current = ticketTypes.get(code)
                .orElseThrow(() -> NotFoundException.of("Ticket type", code));
        TicketType updated = new TicketType(
                code,
                Objects.requireNonNullElse(name, current.name()),
                Objects.requireNonNullElse(weight, current.weight()),
                Objects.requireNonNullElse(active, current.active()));
        ticketTypes.update(updated);
        return updated;
    }
}
