package io.prosperr.assignment.service;

import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.Notification;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.TicketStatus;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.support.IntegrationTest;
import io.prosperr.assignment.support.MutableClock;
import io.prosperr.assignment.support.Teams;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Teams by function: Claims (Asha, Neha; Sam leads, Mira manages) and Refunds (Ravi; Gita leads, Dev manages). Being
 * in a team makes you a specialist in what it handles. Asha also helps out with refunds as a generalist.
 */
class TeamsAndSkillsTest extends IntegrationTest {

    @Autowired
    private TeamService teams;

    @Autowired
    private AgentService agents;

    @Autowired
    private ClientService clients;

    @Autowired
    private UserService users;

    @Autowired
    private TicketTypeService ticketTypes;

    @Autowired
    private LeaveService leaves;

    @Autowired
    private AssignmentService assignments;

    @Autowired
    private QueueService queue;

    @Autowired
    private TicketService tickets;

    @Autowired
    private EscalationService escalations;

    @Autowired
    private NotificationService notifications;

    @Autowired
    private MutableClock clock;

    private UserAccount sam;
    private UserAccount gita;
    private UserAccount mira;
    private UserAccount dev;
    private Team refunds;

    @BeforeEach
    void setUp() {
        ticketTypes.create("refund", "Refund", 2);
        agents.create("asha", "Asha", null, Set.of("claim", "refund"));
        agents.create("ravi", "Ravi", null, Set.of("claim"));
        agents.create("neha", "Neha", null, Set.of("claim"));
        clients.create("acme", "Acme", StrategyName.ROUND_ROBIN);
        List.of("asha", "ravi", "neha").forEach(id -> clients.addMember("acme", id));
        mira = users.create("mira@example.com", "Mira", Role.ADMIN, "password-123");
        dev = users.create("dev@example.com", "Dev", Role.ADMIN, "password-123");
        sam = users.create("sam@example.com", "Sam", Role.SUPERVISOR, "password-123");
        gita = users.create("gita@example.com", "Gita", Role.SUPERVISOR, "password-123");
        Team claims = Teams.team(teams, "Claims", sam.id(), mira.id(), "asha", "neha");
        teams.update(claims.id(), null, null, null, null, Set.of("claim"), null);
        refunds = Teams.team(teams, "Refunds", gita.id(), dev.id(), "ravi");
        refunds = teams.update(refunds.id(), null, null, null, null, Set.of("refund"), null);
    }

    private String send(String ticketId, String type) {
        return assignments.assign(new TicketRequest("acme", ticketId, type)).agentId();
    }

    private List<String> messages(UserAccount user) {
        return notifications.recent(user.id()).stream().map(Notification::message).toList();
    }

    @Test
    void refundsGoToTheSpecialistFirstThenToGeneralists() {
        assertThat(send("R-1", "refund")).isEqualTo("ravi");
        assertThat(send("R-2", "refund")).isEqualTo("ravi");
        assertThat(assignments.list("acme", null, null).getFirst().reason())
                .startsWith("round_robin: specialist in refund; ")
                .contains("Asha (not a refund specialist)", "Neha (doesn't handle refund)");

        leaves.mark("ravi", TODAY, null);
        assertThat(send("R-3", "refund")).isEqualTo("asha");
        assertThat(send("C-1", "claim")).isIn("asha", "neha");
    }

    @Test
    void joiningATeamMakesYouASpecialistAndLeavingUndoesIt() {
        assertThat(agents.get("ravi").specialties()).containsExactly("refund");
        assertThat(agents.get("asha").specialties()).containsExactly("claim");

        teams.removeAgent(refunds.id(), "ravi");

        assertThat(agents.get("ravi").specialties()).isEmpty();
        assertThat(send("R-1", "refund")).isEqualTo("asha");
    }

    @Test
    void anUnusedSpecialistCanStillBeDeleted() {
        agents.create("zed", "Zed", null, Set.of("claim"));
        teams.addAgent(refunds.id(), "zed");
        assertThat(agents.get("zed").specialties()).containsExactly("refund");

        agents.delete("zed");

        assertThat(teams.get(refunds.id()).agentIds()).containsExactly("ravi");
    }

    @Test
    void otherTypesAreSetPerAgentAndTheirTeamsTypesAlwaysCount() {
        Agent neha = agents.setSkills("neha", Map.of("refund", Agent.Skill.HANDLES));
        assertThat(neha.ticketTypes()).isEmpty();
        assertThat(neha.specialties()).containsExactly("claim");

        Agent asha = agents.setSkills("asha", Map.of("refund", Agent.Skill.NO));
        assertThat(asha.ticketTypes()).containsExactly("claim");
        assertThat(agents.setSkills("ravi", Map.of("claim", Agent.Skill.NO)).handles("refund")).isTrue();

        agents.create("zoe", "Zoe", null, Set.of("claim"));
        assertThatThrownBy(() -> agents.setSkills("zoe", Map.of("claim", Agent.Skill.NO, "refund", Agent.Skill.NO)))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void aWaitingRefundTellsTheRefundsLeadAndItsManagerHearsLater() {
        leaves.mark("ravi", TODAY, null);
        leaves.mark("asha", TODAY, null);
        leaves.mark("neha", TODAY, null);
        assertThatThrownBy(() -> send("R-1", "refund")).hasMessageContaining("Queue");

        assertThat(messages(gita)).singleElement().asString().startsWith("R-1 for Acme is waiting");
        assertThat(messages(sam)).isEmpty();

        clock.moveTo(clock.instant().plus(Duration.ofMinutes(16)));
        escalations.escalateOverdue();
        assertThat(messages(dev)).singleElement().asString().startsWith("Escalated: R-1");
        assertThat(messages(mira)).isEmpty();
    }

    @Test
    void aHandOverGoesToTheLeadsOfTheTeamsCoveringThatType() {
        assertThat(send("C-1", "claim")).isEqualTo("asha");
        tickets.changeOwnStatus("asha", "C-1", io.prosperr.assignment.domain.TicketStatus.IN_PROGRESS);

        queue.requestHandover("asha", "C-1", "Customer wants someone else");

        assertThat(messages(sam)).singleElement().asString().startsWith("Asha asks to hand over C-1");
        assertThat(messages(gita)).isEmpty();
    }

    @Test
    void peopleCanBeInSeveralTeamsAndTeamNamesAreUnique() {
        teams.addAgent(refunds.id(), "asha");
        assertThat(teams.of("asha")).extracting(Team::name).containsExactly("Claims", "Refunds");
        teams.update(refunds.id(), null, null, Set.of(gita.id(), sam.id()), Set.of(dev.id(), mira.id()), null, null);
        assertThat(teams.ledBy(sam.id())).extracting(Team::name).containsExactly("Claims", "Refunds");

        assertThatThrownBy(() -> teams.create("claims")).isInstanceOf(AlreadyExistsException.class);
        teams.setTeamsOf("neha", List.of(refunds.id()));
        assertThat(teams.of("neha")).extracting(Team::name).containsExactly("Refunds");

        teams.delete(refunds.id());
        assertThat(teams.listAll()).extracting(Team::name).containsExactly("Claims");
        assertThat(agents.get("ravi").active()).isTrue();
    }
}
