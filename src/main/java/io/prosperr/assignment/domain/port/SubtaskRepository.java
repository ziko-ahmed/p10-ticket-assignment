package io.prosperr.assignment.domain.port;

import io.prosperr.assignment.domain.Subtask;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface SubtaskRepository {

    Subtask add(String ticketId, String title, Instant at);

    Optional<Subtask> get(long subtaskId);

    /** In the order they were added. */
    List<Subtask> forTicket(String ticketId);

    /** For the board: per ticket, how many sub-tasks there are and how many are done. */
    Map<String, Progress> progress(Collection<String> ticketIds);

    void setDone(long subtaskId, boolean done);

    void remove(long subtaskId);

    record Progress(long done, long total) {}
}
