package io.prosperr.assignment;

import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;

import io.prosperr.assignment.support.Api;
import io.prosperr.assignment.support.TestDatabase;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;

/** The brief's demo check (D1–D7), end to end over HTTP, including a real restart. */
class DemoFlowTest {

    @Test
    void demoFlow() {
        try (ConfigurableApplicationContext service = start()) {
            TestDatabase.reset(service.getBean(JdbcTemplate.class));
            Api api = Api.of(service);
            api.setUpDemo();

            // D1: six Acme tickets are shared between Asha, Ravi and Neha
            assertThat(api.send("acme", 6)).containsExactly("Asha", "Ravi", "Neha", "Asha", "Ravi", "Neha");

            // D2: Neha on leave today, so only Asha and Ravi. Her 2 not-started tickets move to them straight away
            long nehaLeave = api.markLeave("neha", TODAY);
            assertThat(Api.content(api.get("/assignments?agent_id=neha"))).contains("\"status\":\"moved\"");
            assertThat(api.send("acme", 4)).containsExactly("Asha", "Ravi", "Asha", "Ravi");

            // D3: Neha's leave ends, and she's back in the rotation
            api.endLeave(nehaLeave);
            assertThat(api.send("acme", 3)).containsExactly("Neha", "Asha", "Ravi");

            // D4: Asha on leave, and her not-started tickets move. Globex all to Vikram, Acme to Ravi and Neha
            long ashaLeave = api.markLeave("asha", TODAY);
            List<String> reasons = Api.read(api.get("/assignments?client_id=acme"), "$[*].reason");
            assertThat(reasons).anyMatch(reason -> reason.startsWith("re-assigned: Asha on leave 07 Dec"));
            assertThat(api.send("globex", 3)).containsExactly("Vikram", "Vikram", "Vikram");
            assertThat(api.send("acme", 2)).containsExactly("Neha", "Ravi");

            // D5: least-loaded. Today's work so far: Neha 5, Ravi 10, since moved tickets count for their new owner
            api.useStrategy("acme", "least_loaded");
            List<MockHttpServletResponse> picks = List.of(
                    Api.ok(api.assign("acme")), Api.ok(api.assign("acme")), Api.ok(api.assign("acme")));
            assertThat(picks.stream().map(p -> (String) Api.read(p, "$.agent_name")))
                    .containsExactly("Neha", "Neha", "Neha");
            assertThat((String) Api.read(picks.get(0), "$.reason")).contains("Neha 5, Ravi 10");
            assertThat((String) Api.read(picks.get(2), "$.reason")).contains("Neha 7, Ravi 10");

            // D6: every Globex agent on leave gives a clear answer, not a pick: the ticket waits in the Queue.
            // Vikram's 3 not-started Globex tickets go to the queue too, since nobody else can take them
            long vikramLeave = api.markLeave("vikram", TODAY);
            MockHttpServletResponse noAgent = api.assign("globex");
            assertThat(noAgent.getStatus()).isEqualTo(202);
            assertThat((String) Api.read(noAgent, "$.status")).isEqualTo("in_queue");
            List<String> skipped = Api.read(noAgent, "$.details.skipped[*].agent_id");
            assertThat(skipped).containsExactlyInAnyOrder("vikram", "asha");
            String waiting = Api.read(noAgent, "$.ticket_id");
            assertThat((String) Api.read(api.get("/tickets/" + waiting), "$.status")).isEqualTo("in_queue");

            // D7 (before the restart): everyone back, Acme on round-robin again
            api.endLeave(ashaLeave);
            api.endLeave(vikramLeave);
            api.useStrategy("acme", "round_robin");
            assertThat(api.send("acme", 2)).containsExactly("Asha", "Ravi");
        }

        // D7: after a restart, round-robin carries on instead of starting from Asha again
        try (ConfigurableApplicationContext restarted = start()) {
            assertThat(Api.of(restarted).send("acme", 1)).containsExactly("Neha");
        }
    }

    /** Settings go in as command-line args, which outrank application.yml (builder.properties() would not). */
    private static ConfigurableApplicationContext start() {
        Map<String, Object> settings = new HashMap<>(TestDatabase.properties());
        settings.put("assignment.main-app-api-key", Api.KEY);
        settings.put("assignment.clock-override", "2026-12-07T10:00:00+05:30");
        settings.put("spring.docker.compose.enabled", "false");
        settings.put("assignment.move-tickets-cron", "-");
        settings.put("server.port", "0");
        String[] args = settings.entrySet().stream()
                .map(setting -> "--" + setting.getKey() + "=" + setting.getValue())
                .toArray(String[]::new);
        return new SpringApplicationBuilder(AssignmentServiceApplication.class).run(args);
    }
}
