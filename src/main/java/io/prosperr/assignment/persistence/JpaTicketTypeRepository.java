package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.TicketType;
import io.prosperr.assignment.domain.port.TicketTypeRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaTicketTypeRepository implements TicketTypeRepository {

    private final TicketTypeJpa ticketTypes;

    JpaTicketTypeRepository(TicketTypeJpa ticketTypes) {
        this.ticketTypes = ticketTypes;
    }

    @Override
    public void add(TicketType ticketType) {
        ticketTypes.save(new TicketTypeEntity(ticketType));
    }

    @Override
    public Optional<TicketType> get(String code) {
        return ticketTypes.findById(code).map(TicketTypeEntity::toDomain);
    }

    @Override
    public List<TicketType> listAll() {
        return ticketTypes.findAllByOrderByCodeAsc().stream().map(TicketTypeEntity::toDomain).toList();
    }

    @Override
    public boolean isUsed(String code) {
        return ticketTypes.isUsed(code);
    }

    @Override
    public void delete(String code) {
        ticketTypes.deleteById(code);
    }

    @Override
    public void update(TicketType ticketType) {
        ticketTypes.findById(ticketType.code()).ifPresent(row -> row.update(ticketType));
    }
}
