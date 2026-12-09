package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.TicketType;
import java.util.List;
import java.util.Optional;

public interface TicketTypeRepository {

    void add(TicketType ticketType);

    Optional<TicketType> get(String code);

    List<TicketType> listAll();

    void update(TicketType ticketType);

    /** Whether any ticket or log entry carries this type. */
    boolean isUsed(String code);

    void delete(String code);
}
