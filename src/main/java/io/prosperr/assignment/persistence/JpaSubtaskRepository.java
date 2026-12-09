package io.prosperr.assignment.persistence;

import io.prosperr.assignment.domain.Subtask;
import io.prosperr.assignment.domain.port.SubtaskRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
public class JpaSubtaskRepository implements SubtaskRepository {

    private final SubtaskJpa subtasks;

    JpaSubtaskRepository(SubtaskJpa subtasks) {
        this.subtasks = subtasks;
    }

    @Override
    public Subtask add(String ticketId, String title, Instant at) {
        int position = subtasks.lastPosition(ticketId) + 1;
        return subtasks.save(new SubtaskEntity(ticketId, title, position, at)).toDomain();
    }

    @Override
    public Optional<Subtask> get(long subtaskId) {
        return subtasks.findById(subtaskId).map(SubtaskEntity::toDomain);
    }

    @Override
    public List<Subtask> forTicket(String ticketId) {
        return subtasks.findByTicketIdOrderByPositionAscIdAsc(ticketId).stream().map(SubtaskEntity::toDomain).toList();
    }

    @Override
    public Map<String, Progress> progress(Collection<String> ticketIds) {
        if (ticketIds.isEmpty()) {
            return Map.of();
        }
        return subtasks.progress(ticketIds).stream().collect(Collectors.toMap(
                SubtaskJpa.ProgressRow::getTicketId, row -> new Progress(row.getDone(), row.getTotal())));
    }

    @Override
    public void setDone(long subtaskId, boolean done) {
        subtasks.findById(subtaskId).ifPresent(row -> row.setDone(done));
    }

    @Override
    public void remove(long subtaskId) {
        subtasks.deleteById(subtaskId);
    }
}
