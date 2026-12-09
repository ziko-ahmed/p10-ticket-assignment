package io.prosperr.assignment.service;

import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.AssignmentStatus;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.NoAvailableAgentException;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AssignmentServiceTest extends IntegrationTest {

    @Autowired
    private AssignmentService assignments;

    @Autowired
    private AgentService agents;

    @Autowired
    private ClientService clients;

    @Autowired
    private TicketTypeService ticketTypes;

    @Autowired
    private LeaveService leaves;

    @BeforeEach
    void acme() {
        ticketTypes.create("refund", "Refund", 2);
        agents.create("asha", "Asha", null, Set.of("claim"));
        agents.create("ravi", "Ravi", null, Set.of("claim", "refund"));
        agents.create("neha", "Neha", null, Set.of("claim"));
        clients.create("acme", "Acme", StrategyName.ROUND_ROBIN);
        for (String agentId : List.of("asha", "ravi", "neha")) {
            clients.addMember("acme", agentId);
        }
    }

    private Assignment assign(String ticketId, String ticketType) {
        return assignments.assign(new TicketRequest("acme", ticketId, ticketType));
    }

    private String assignClaim(String ticketId) {
        return assign(ticketId, "claim").agentName();
    }

    @Test
    void sameTicketTwiceGetsTheSameAgent() {
        Assignment first = assign("T-1", "claim");
        Assignment again = assign("T-1", "claim");
        assertThat(again).isEqualTo(first);
        assertThat(assignClaim("T-2")).isEqualTo("Ravi");
    }

    @Test
    void twoTicketsAtTheSameMomentNeverGetTheSameNextAgent() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<String>> picks = IntStream.range(0, 30)
                    .mapToObj(i -> pool.submit(() -> assignClaim("T-" + i)))
                    .toList();
            List<String> names = new ArrayList<>();
            for (Future<String> pick : picks) {
                names.add(pick.get());
            }
            assertThat(names).filteredOn("Asha"::equals).hasSize(10);
            assertThat(names).filteredOn("Ravi"::equals).hasSize(10);
            assertThat(names).filteredOn("Neha"::equals).hasSize(10);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void deactivatedAgentsGetNoTicketsUntilTheyAreBack() {
        agents.update("ravi", null, null, false, null);
        assertThat(List.of(assignClaim("T-1"), assignClaim("T-2"), assignClaim("T-3")))
                .containsExactly("Asha", "Neha", "Asha");

        agents.update("ravi", null, null, true, null);
        assertThat(assignClaim("T-4")).isEqualTo("Ravi");
    }

    @Test
    void ticketIdReusedForAnotherClientIsRejected() {
        clients.create("globex", "Globex", StrategyName.ROUND_ROBIN);
        clients.addMember("globex", "asha");
        assignClaim("T-1");
        assertThatThrownBy(() -> assignments.assign(new TicketRequest("globex", "T-1", "claim")))
                .isInstanceOf(AlreadyExistsException.class);
    }

    @Test
    void noAgentIsLoggedAndTheTicketCanBeRetried() {
        List<Long> leaveIds = List.of("asha", "ravi", "neha").stream()
                .map(agentId -> leaves.mark(agentId, TODAY, null).id())
                .toList();
        assertThatThrownBy(() -> assignClaim("T-1")).isInstanceOf(NoAvailableAgentException.class);
        assertThat(assignments.list("acme", null, null))
                .singleElement()
                .extracting(Assignment::status)
                .isEqualTo(AssignmentStatus.NO_AGENT);

        leaveIds.forEach(leaves::end);
        assertThat(assignClaim("T-1")).isEqualTo("Asha");
    }

    @Test
    void ticketTypeGoesToAgentsWhoHandleIt() {
        Assignment assignment = assign("R-1", "refund");
        assertThat(assignment.agentName()).isEqualTo("Ravi");
        assertThat(assignment.reason()).contains("Neha (doesn't handle refund)");
    }

    @Test
    void fallsBackToAnyoneWhenNoHandlerIsIn() {
        leaves.mark("ravi", TODAY, null);
        Assignment assignment = assign("R-1", "refund");
        assertThat(assignment.agentName()).isEqualTo("Asha");
        assertThat(assignment.reason()).contains("nobody available handles refund");
    }

    @Test
    void leastLoadedCountsTicketWeights() {
        clients.setStrategy("acme", StrategyName.LEAST_LOADED);
        assertThat(assign("R-1", "refund").agentName()).isEqualTo("Ravi");
        List<String> picks = IntStream.range(0, 5).mapToObj(n -> assignClaim("T-" + n)).toList();
        assertThat(picks).containsExactly("Asha", "Neha", "Asha", "Neha", "Ravi");
    }

    @Test
    void unknownTicketTypeIsRejected() {
        assertThatThrownBy(() -> assign("T-1", "lost-luggage")).isInstanceOf(InvalidRequestException.class);
    }
}
