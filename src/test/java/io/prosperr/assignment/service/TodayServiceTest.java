package io.prosperr.assignment.service;

import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;

import io.prosperr.assignment.service.TodayView.ClientDay;
import io.prosperr.assignment.service.TodayView.MemberDay;
import io.prosperr.assignment.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TodayServiceTest extends IntegrationTest {

    @Autowired
    private TodayService today;

    @BeforeEach
    void demo() {
        api.setUpDemo();
    }

    @Test
    void showsWhoIsAvailableAndTheirTicketsPerClientAndInAll() {
        api.markLeave("neha", TODAY);
        api.send("acme", 2);
        api.send("globex", 1);

        TodayView view = today.today();

        assertThat(view.date()).isEqualTo(TODAY);
        ClientDay acme = client(view, "acme");
        assertThat(acme.covered()).isTrue();
        assertThat(member(acme, "asha"))
                .extracting(MemberDay::available, MemberDay::ticketsHere)
                .containsExactly(true, 1L);
        assertThat(member(acme, "neha").available()).isFalse();
        assertThat(member(acme, "neha").leave().dates().label()).isEqualTo("07 Dec");

        MemberDay ashaAtGlobex = member(client(view, "globex"), "asha");
        assertThat(ashaAtGlobex.ticketsHere()).isZero();
        assertThat(ashaAtGlobex.ticketsAllClients()).isEqualTo(1);
    }

    @Test
    void flagsAClientWithNobodyAvailable() {
        api.markLeave("vikram", TODAY);
        api.markLeave("asha", TODAY);
        api.assign("globex");

        ClientDay globex = client(today.today(), "globex");

        assertThat(globex.covered()).isFalse();
        assertThat(globex.noAgentAttempts()).isEqualTo(1);
    }

    private static ClientDay client(TodayView view, String clientId) {
        return view.clients().stream().filter(day -> day.client().id().equals(clientId)).findFirst().orElseThrow();
    }

    private static MemberDay member(ClientDay day, String agentId) {
        return day.members().stream().filter(m -> m.agent().id().equals(agentId)).findFirst().orElseThrow();
    }
}
