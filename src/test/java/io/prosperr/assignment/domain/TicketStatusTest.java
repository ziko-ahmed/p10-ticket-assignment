package io.prosperr.assignment.domain;

import static io.prosperr.assignment.domain.TicketStatus.ASSIGNED;
import static io.prosperr.assignment.domain.TicketStatus.CLOSED;
import static io.prosperr.assignment.domain.TicketStatus.IN_PROGRESS;
import static io.prosperr.assignment.domain.TicketStatus.IN_QUEUE;
import static io.prosperr.assignment.domain.TicketStatus.RESOLVED;
import static io.prosperr.assignment.domain.TicketStatus.WAITING_ON_CUSTOMER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class TicketStatusTest {

    private static final Instant AT = Instant.parse("2026-12-07T04:30:00Z");

    @Test
    void theNormalPathFromAssignedToClosed() {
        assertThat(ASSIGNED.next()).containsExactly(IN_PROGRESS);
        assertThat(IN_PROGRESS.next()).containsExactly(WAITING_ON_CUSTOMER, RESOLVED);
        assertThat(WAITING_ON_CUSTOMER.next()).containsExactly(IN_PROGRESS, RESOLVED);
        assertThat(RESOLVED.next()).containsExactly(CLOSED, IN_PROGRESS);
        assertThat(CLOSED.next()).isEmpty();
    }

    @Test
    void onlyAnAssignmentTakesATicketOutOfTheQueue() {
        assertThat(IN_QUEUE.next()).isEmpty();
        assertThat(IN_QUEUE.isOpen()).isTrue();
        assertThat(IN_QUEUE.isStarted()).isFalse();

        Ticket waiting = Ticket.queued("T-1", "acme", "claim", Ticket.About.NOTHING, AT);
        assertThat(waiting.agentId()).isNull();
        Ticket owned = waiting.ownedBy("asha", AT.plusSeconds(60));
        assertThat(owned.status()).isEqualTo(ASSIGNED);
        assertThat(owned.agentId()).isEqualTo("asha");
        assertThat(owned.toQueue(AT).agentId()).isNull();
    }

    @Test
    void openAndStarted() {
        assertThat(ASSIGNED.isOpen()).isTrue();
        assertThat(WAITING_ON_CUSTOMER.isOpen()).isTrue();
        assertThat(RESOLVED.isOpen()).isFalse();
        assertThat(CLOSED.isOpen()).isFalse();

        assertThat(ASSIGNED.isStarted()).isFalse();
        assertThat(IN_PROGRESS.isStarted()).isTrue();
        assertThat(WAITING_ON_CUSTOMER.isStarted()).isTrue();
        assertThat(RESOLVED.isStarted()).isFalse();
    }

    @Test
    void aTicketOnlyMovesAlongAllowedSteps() {
        Ticket ticket =
                new Ticket("T-1", "acme", "claim", "Parcel arrived damaged", "Priya Sharma", "asha", ASSIGNED, AT, AT);
        Instant later = AT.plusSeconds(60);

        Ticket started = ticket.moveTo(IN_PROGRESS, later);
        assertThat(started.status()).isEqualTo(IN_PROGRESS);
        assertThat(started.updatedAt()).isEqualTo(later);
        assertThat(started.assignedAt()).isEqualTo(AT);

        assertThatThrownBy(() -> ticket.moveTo(RESOLVED, later))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("A ticket can't go from Not started to Resolved");
        assertThatThrownBy(() -> started.moveTo(RESOLVED, later).moveTo(CLOSED, later).moveTo(IN_PROGRESS, later))
                .isInstanceOf(InvalidRequestException.class);
    }
}
