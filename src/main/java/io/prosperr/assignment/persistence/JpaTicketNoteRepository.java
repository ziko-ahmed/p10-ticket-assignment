package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.TicketNote;
import io.prosperr.assignment.domain.port.TicketNoteRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
public class JpaTicketNoteRepository implements TicketNoteRepository {

    private final TicketNoteJpa notes;

    JpaTicketNoteRepository(TicketNoteJpa notes) {
        this.notes = notes;
    }

    @Override
    public TicketNote add(TicketNote note) {
        return notes.save(new TicketNoteEntity(note)).toDomain();
    }

    @Override
    public List<TicketNote> forTicket(String ticketId) {
        return notes.findByTicketIdOrderByIdAsc(ticketId).stream().map(TicketNoteEntity::toDomain).toList();
    }

    @Override
    public Map<String, Long> counts(Collection<String> ticketIds) {
        if (ticketIds.isEmpty()) {
            return Map.of();
        }
        return notes.counts(ticketIds).stream()
                .collect(Collectors.toMap(TicketNoteJpa.CountRow::getTicketId, TicketNoteJpa.CountRow::getTotal));
    }
}
