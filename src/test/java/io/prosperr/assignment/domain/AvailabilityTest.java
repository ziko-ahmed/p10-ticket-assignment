package io.prosperr.assignment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.prosperr.assignment.domain.Availability.Candidates;
import io.prosperr.assignment.domain.Availability.Skip;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AvailabilityTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);
    private static final Member ASHA = new Member("acme", new Agent("asha", "Asha"), 1);
    private static final Member RAVI =
            new Member("acme", new Agent("ravi", "Ravi", null, true, Set.of("claim", "refund")), 2);
    private static final Member NEHA = new Member("acme", new Agent("neha", "Neha", null, true, Set.of("claim")), 3);

    private static Leave onLeave(Member member) {
        return new Leave(1, member.agent().id(), DateRange.single(TODAY), LeaveSource.MANUAL);
    }

    @Test
    void skipsAgentsOnLeaveAndSaysWhy() {
        Candidates result = Availability.find(List.of(ASHA, RAVI, NEHA), List.of(onLeave(NEHA)), TODAY, "claim");
        assertThat(result.eligible()).containsExactly(ASHA, RAVI);
        assertThat(result.skipped()).extracting(Skip::why).containsExactly("on leave 07 Dec");
    }

    @Test
    void keepsOnlyAgentsWhoHandleTheType() {
        Candidates result = Availability.find(List.of(ASHA, RAVI, NEHA), List.of(), TODAY, "refund");
        assertThat(result.eligible()).containsExactly(ASHA, RAVI);
        assertThat(result.skipped()).extracting(Skip::why).containsExactly("doesn't handle refund");
        assertThat(result.fallback()).isFalse();
    }

    @Test
    void fallsBackToAnyoneAvailableWhenNoHandlerIsIn() {
        Candidates result = Availability.find(List.of(RAVI, NEHA), List.of(onLeave(RAVI)), TODAY, "refund");
        assertThat(result.eligible()).containsExactly(NEHA);
        assertThat(result.fallback()).isTrue();
    }

    @Test
    void nobodyWhenEveryoneIsOnLeave() {
        Candidates result =
                Availability.find(List.of(ASHA, NEHA), List.of(onLeave(ASHA), onLeave(NEHA)), TODAY, "claim");
        assertThat(result.eligible()).isEmpty();
        assertThat(result.skipped()).hasSize(2);
    }

    @Test
    void specialistsComeFirstThenGeneralists() {
        Member refundPro = new Member("acme",
                new Agent("vikram", "Vikram", null, true, Set.of("claim"), Set.of("refund")), 4);

        Candidates refund = Availability.find(List.of(ASHA, RAVI, NEHA, refundPro), List.of(), TODAY, "refund");
        assertThat(refund.eligible()).containsExactly(refundPro);
        assertThat(refund.specialists()).isTrue();
        assertThat(refund.skipped()).extracting(Skip::why)
                .contains("doesn't handle refund", "not a refund specialist");

        Candidates specialistAway =
                Availability.find(List.of(ASHA, RAVI, refundPro), List.of(onLeave(refundPro)), TODAY, "refund");
        assertThat(specialistAway.eligible()).containsExactly(ASHA, RAVI);
        assertThat(specialistAway.specialists()).isFalse();
    }

    @Test
    void aSpecialtyAlwaysCountsAsATypeTheyHandle() {
        Agent agent = new Agent("vikram", "Vikram", null, true, Set.of("claim"), Set.of("refund"));
        assertThat(agent.handles("refund")).isTrue();
        assertThat(agent.skill("refund")).isEqualTo(Agent.Skill.SPECIALIST);
        assertThat(agent.skill("claim")).isEqualTo(Agent.Skill.HANDLES);
        assertThat(agent.skill("inquiry")).isEqualTo(Agent.Skill.NO);
    }
}
