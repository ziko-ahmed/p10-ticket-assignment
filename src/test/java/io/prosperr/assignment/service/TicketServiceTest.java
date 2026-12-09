package io.prosperr.assignment.service;

import static io.prosperr.assignment.domain.TicketStatus.ASSIGNED;
import static io.prosperr.assignment.domain.TicketStatus.CLOSED;
import static io.prosperr.assignment.domain.TicketStatus.IN_PROGRESS;
import static io.prosperr.assignment.domain.TicketStatus.IN_QUEUE;
import static io.prosperr.assignment.domain.TicketStatus.RESOLVED;
import static io.prosperr.assignment.support.TestTimes.MONDAY_10AM;
import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.NoAvailableAgentException;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.service.AgentDesk.Item;
import io.prosperr.assignment.support.IntegrationTest;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TicketServiceTest extends IntegrationTest {

    @Autowired
    private TicketService tickets;

    @Autowired
    private AssignmentService assignments;

    @Autowired
    private AgentService agents;

    @Autowired
    private ClientService clients;

    @Autowired
    private LeaveService leaves;

    @BeforeEach
    void acme() {
        agents.create("asha", "Asha", null, Set.of());
        agents.create("ravi", "Ravi", null, Set.of());
        clients.create("acme", "Acme", StrategyName.ROUND_ROBIN);
        clients.addMember("acme", "asha");
        clients.addMember("acme", "ravi");
    }

    private String assign(String ticketId) {
        return assignments.assign(new TicketRequest("acme", ticketId, "claim")).agentId();
    }

    @Test
    void assigningCreatesANotStartedTicket() {
        assertThat(assign("T-1")).isEqualTo("asha");
        assign("T-1");

        Ticket ticket = tickets.get("T-1");
        assertThat(ticket.status()).isEqualTo(ASSIGNED);
        assertThat(ticket.agentId()).isEqualTo("asha");
        assertThat(ticket.clientId()).isEqualTo("acme");
        assertThat(ticket.assignedAt()).isEqualTo(MONDAY_10AM);
    }

    @Test
    void nobodyAvailableMeansTheTicketWaitsForASupervisor() {
        leaves.mark("asha", TODAY, null);
        leaves.mark("ravi", TODAY, null);

        assertThatThrownBy(() -> assign("T-1")).isInstanceOf(NoAvailableAgentException.class);
        Ticket waiting = tickets.get("T-1");
        assertThat(waiting.status()).isEqualTo(IN_QUEUE);
        assertThat(waiting.agentId()).isNull();
        assertThatThrownBy(() -> tickets.changeOwnStatus("asha", "T-1", IN_PROGRESS))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> tickets.changeStatus("T-1", IN_PROGRESS))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void anAgentMovesTheirOwnTicket() {
        assign("T-1");
        clock.moveTo(MONDAY_10AM.plus(Duration.ofMinutes(5)));

        Ticket started = tickets.changeOwnStatus("asha", "T-1", IN_PROGRESS);

        assertThat(started.status()).isEqualTo(IN_PROGRESS);
        assertThat(tickets.get("T-1").updatedAt()).isEqualTo(MONDAY_10AM.plus(Duration.ofMinutes(5)));
    }

    @Test
    void someoneElsesTicketIsNotFound() {
        assign("T-1");
        assign("T-2");

        assertThatThrownBy(() -> tickets.changeOwnStatus("asha", "T-2", IN_PROGRESS))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> tickets.changeOwnStatus("asha", "T-404", IN_PROGRESS))
                .isInstanceOf(NotFoundException.class);
        assertThat(tickets.get("T-2").status()).isEqualTo(ASSIGNED);
    }

    @Test
    void aBadStepIsRefused() {
        assign("T-1");

        assertThatThrownBy(() -> tickets.changeOwnStatus("asha", "T-1", CLOSED))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> tickets.changeStatus("T-1", RESOLVED))
                .isInstanceOf(InvalidRequestException.class);
        assertThat(tickets.get("T-1").status()).isEqualTo(ASSIGNED);
    }

    @Test
    void theDeskShowsOpenTicketsAndWhatWasDoneToday() {
        clock.moveTo(MONDAY_10AM.minus(Duration.ofDays(1)));
        assign("OLD-DONE");
        assign("R-1");
        assign("OLD-OPEN");
        tickets.changeStatus("OLD-DONE", IN_PROGRESS);
        tickets.changeStatus("OLD-DONE", RESOLVED);

        clock.moveTo(MONDAY_10AM);
        assign("R-2");
        assign("NEW-DONE");
        tickets.changeOwnStatus("asha", "NEW-DONE", IN_PROGRESS);
        tickets.changeOwnStatus("asha", "NEW-DONE", RESOLVED);

        AgentDesk desk = tickets.desk("asha");

        assertThat(ids(desk.open())).containsExactlyInAnyOrder("OLD-OPEN");
        assertThat(ids(desk.doneToday())).containsExactly("NEW-DONE");
        Item done = desk.doneToday().getFirst();
        assertThat(done.clientName()).isEqualTo("Acme");
        assertThat(done.reason()).startsWith("round_robin");
        assertThat(ids(tickets.desk("ravi").open())).containsExactlyInAnyOrder("R-1", "R-2");
    }

    @Test
    void statusesForTheLog() {
        assign("T-1");
        tickets.changeStatus("T-1", IN_PROGRESS);

        assertThat(tickets.statuses(List.of("T-1", "T-404"))).containsOnlyKeys("T-1").containsValue(IN_PROGRESS);
        assertThat(tickets.statuses(List.of())).isEmpty();
    }

    private static List<String> ids(List<Item> items) {
        return items.stream().map(item -> item.ticket().id()).toList();
    }
}
