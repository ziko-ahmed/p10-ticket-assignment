package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.TicketNote;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface TicketNoteRepository {

    TicketNote add(TicketNote note);

    /** Oldest first. */
    List<TicketNote> forTicket(String ticketId);

    /** For the board: how many notes each ticket has. */
    Map<String, Long> counts(Collection<String> ticketIds);
}
