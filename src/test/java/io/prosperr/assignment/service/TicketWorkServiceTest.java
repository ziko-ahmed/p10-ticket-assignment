package io.prosperr.assignment.service;

import static io.prosperr.assignment.domain.TicketStatus.IN_PROGRESS;
import static io.prosperr.assignment.domain.TicketStatus.RESOLVED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.Priority;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.Subtask;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketNote;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.support.IntegrationTest;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Working a ticket: priority, the agent's checklist, notes, and who may do what. */
class TicketWorkServiceTest extends IntegrationTest {

    @Autowired
    private TicketWorkService work;

    @Autowired
    private TicketService tickets;

    @Autowired
    private AssignmentService assignments;

    @Autowired
    private AgentService agents;

    @Autowired
    private ClientService clients;

    @Autowired
    private UserService users;

    private UserAccount asha;
    private UserAccount ravi;
    private UserAccount sam;

    @BeforeEach
    void team() {
        agents.create("asha", "Asha", null, Set.of());
        agents.create("ravi", "Ravi", null, Set.of());
        clients.create("acme", "Acme", StrategyName.ROUND_ROBIN);
        clients.addMember("acme", "asha");
        clients.addMember("acme", "ravi");
        asha = users.createAgentLogin("asha@example.com", "Asha", "asha", "agent-pass-123");
        ravi = users.createAgentLogin("ravi@example.com", "Ravi", "ravi", "agent-pass-123");
        sam = users.create("sam@example.com", "Sam", Role.SUPERVISOR, "sam-pass-123");
        assignments.assign(new TicketRequest("acme", "A-1", "claim", new Ticket.About(
                "Parcel arrived damaged", "Priya Sharma", "The box was crushed and the lamp inside is broken.",
                Priority.HIGH)));
    }

    @Test
    void theMainAppSendsADescriptionAndPriority() {
        Ticket ticket = tickets.get("A-1");

        assertThat(ticket.description()).isEqualTo("The box was crushed and the lamp inside is broken.");
        assertThat(ticket.priority()).isEqualTo(Priority.HIGH);
        assignments.assign(new TicketRequest("acme", "A-2", "claim"));
        assertThat(tickets.get("A-2").priority()).isEqualTo(Priority.NORMAL);
    }

    @Test
    void priorityCanChangeLaterButNeverChangesTheOwner() {
        assertThat(tickets.changePriority("A-1", Priority.URGENT).priority()).isEqualTo(Priority.URGENT);
        assertThat(tickets.changePriority(asha, "A-1", Priority.LOW).priority()).isEqualTo(Priority.LOW);
        assertThat(tickets.changePriority(sam, "A-1", Priority.NORMAL).priority()).isEqualTo(Priority.NORMAL);
        assertThatThrownBy(() -> tickets.changePriority(ravi, "A-1", Priority.URGENT))
                .isInstanceOf(NotFoundException.class);
        assertThat(tickets.get("A-1").agentId()).isEqualTo("asha");
    }

    @Test
    void theAgentKeepsAChecklist() {
        Subtask call = work.addSubtask(asha, "A-1", "  Call the courier  ");
        Subtask photo = work.addSubtask(asha, "A-1", "Ask for a photo of the box");

        work.toggleSubtask(asha, call.id());

        TicketDetail detail = work.detail(asha, "A-1");
        assertThat(detail.subtasks()).extracting(Subtask::title)
                .containsExactly("Call the courier", "Ask for a photo of the box");
        assertThat(detail.subtasksDone()).isEqualTo(1);
        assertThat(work.toggleSubtask(asha, call.id()).done()).isFalse();
        work.removeSubtask(asha, photo.id());
        assertThat(work.detail(asha, "A-1").subtasks()).hasSize(1);
    }

    @Test
    void onlyTheTicketsAgentChangesTheChecklist() {
        Subtask call = work.addSubtask(asha, "A-1", "Call the courier");

        assertThatThrownBy(() -> work.addSubtask(sam, "A-1", "Do it"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Only A-1's agent changes its sub-tasks");
        assertThatThrownBy(() -> work.toggleSubtask(ravi, call.id())).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> work.addSubtask(asha, "A-1", "  ")).hasMessage("Write a sub-task first");
        assertThat(work.detail(sam, "A-1").subtasks()).hasSize(1);
        assertThat(work.detail(sam, "A-1").mine()).isFalse();
        assertThat(work.detail(asha, "A-1").mine()).isTrue();
    }

    @Test
    void aFinishedTicketsChecklistIsFrozen() {
        tickets.changeOwnStatus("asha", "A-1", IN_PROGRESS);
        tickets.changeOwnStatus("asha", "A-1", RESOLVED);

        assertThatThrownBy(() -> work.addSubtask(asha, "A-1", "One more"))
                .hasMessage("A-1 is finished, so its sub-tasks can't change");
    }

    @Test
    void theAgentAndSupervisorsLeaveNotes() {
        work.addNote(asha, "A-1", "Courier says it was dropped.");
        work.addNote(sam, "A-1", "Offer a replacement, not a refund.");

        assertThat(work.detail(asha, "A-1").notes())
                .extracting(TicketNote::authorName, TicketNote::authorRole, TicketNote::body)
                .containsExactly(
                        tuple("Asha", "Agent", "Courier says it was dropped."),
                        tuple("Sam", "Supervisor", "Offer a replacement, not a refund."));
        assertThatThrownBy(() -> work.addNote(ravi, "A-1", "Hi")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void theChecklistAndNotesStayWithTheTicketWhenItMoves() {
        work.addSubtask(asha, "A-1", "Call the courier");
        work.addNote(asha, "A-1", "Started on it");
        tickets.changeOwnStatus("asha", "A-1", IN_PROGRESS);

        assignments.assignByHand("A-1", "asha", "ravi", "test move");

        TicketDetail forRavi = work.detail(ravi, "A-1");
        assertThat(forRavi.subtasks()).hasSize(1);
        assertThat(forRavi.notes()).hasSize(1);
        assertThat(forRavi.mine()).isTrue();
        assertThat(List.of(forRavi.ownerName(), forRavi.clientName())).containsExactly("Ravi", "Acme");
    }
}
