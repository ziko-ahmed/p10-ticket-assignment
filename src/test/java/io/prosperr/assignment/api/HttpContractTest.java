package io.prosperr.assignment.api;

import static io.prosperr.assignment.support.Api.ok;
import static io.prosperr.assignment.support.Api.content;
import static io.prosperr.assignment.support.Api.read;
import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.support.Api;
import io.prosperr.assignment.support.IntegrationTest;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class HttpContractTest extends IntegrationTest {

    @BeforeEach
    void demo() {
        api.setUpDemo();
    }

    @Test
    void healthNeedsNoKey() {
        assertThat((String) read(ok(api.withoutKey().get("/health")), "$.status")).isEqualTo("up");
    }

    @Test
    void clientsAgentsAndTicketTypesCanBeUpdatedAndDeleted() {
        ok(api.patch("/clients/globex", "{\"name\":\"Globex Ltd\"}"));
        assertThat((String) read(api.get("/clients/globex"), "$.name")).isEqualTo("Globex Ltd");
        assertThat(api.patch("/clients/globex", "{}").getStatus()).isEqualTo(422);

        assertThat(api.delete("/clients/globex").getStatus()).isEqualTo(204);
        assertThat(api.delete("/agents/vikram").getStatus()).isEqualTo(204);
        assertThat(api.get("/agents/vikram").getStatus()).isEqualTo(404);

        ok(api.assign("acme"));
        assertThat(api.delete("/clients/acme").getStatus()).isEqualTo(422);
        assertThat(api.delete("/ticket-types/claim").getStatus()).isEqualTo(422);
        assertThat(api.withoutKey().delete("/agents/neha").getStatus()).isEqualTo(401);
    }

    @Test
    void teamsAndSpecialtiesOverTheApi() {
        ok(api.post("/ticket-types", "{\"code\":\"refund\",\"name\":\"Refund\",\"weight\":2}"));
        MockHttpServletResponse created = api.post("/teams",
                "{\"name\":\"Refunds\",\"agent_ids\":[\"ravi\",\"asha\"],\"ticket_types\":[\"refund\"]}");
        assertThat(created.getStatus()).isEqualTo(201);
        Number id = read(created, "$.id");
        assertThat((List<Object>) read(created, "$.agent_ids")).containsExactly("asha", "ravi");
        assertThat((List<Object>) read(api.get("/agents/ravi"), "$.specialties")).containsExactly("refund");
        ok(api.patch("/teams/" + id, "{\"client_ids\":[\"acme\"]}"));
        assertThat((List<Object>) read(api.get("/teams/" + id), "$.client_ids")).containsExactly("acme");
        assertThat(api.post("/teams", "{\"name\":\"refunds\"}").getStatus()).isEqualTo(409);
        assertThat(api.delete("/teams/" + id).getStatus()).isEqualTo(204);
        assertThat(api.get("/teams/" + id).getStatus()).isEqualTo(404);
        assertThat(api.withoutKey().get("/teams").getStatus()).isEqualTo(401);
    }

    @Test
    void everyJsonEndpointNeedsTheApiKey() {
        Api noKey = api.withoutKey();
        List<MockHttpServletResponse> responses = List.of(
                noKey.post("/assign", "{\"client_id\":\"acme\",\"ticket_id\":\"T-1\"}"),
                noKey.get("/clients"),
                noKey.post("/agents", "{\"id\":\"meera\",\"name\":\"Meera\"}"),
                noKey.get("/assignments"),
                noKey.get("/tickets/T-1"),
                noKey.patch("/tickets/T-1", "{\"status\":\"in_progress\"}"));
        assertThat(responses).allSatisfy(response -> {
            assertThat(response.getStatus()).isEqualTo(401);
            assertThat((String) read(response, "$.error")).isEqualTo("INVALID_API_KEY");
        });
    }

    @Test
    void ticketsCarryADescriptionAndAPriorityTheMainAppCanChange() {
        Api.ok(api.post("/assign", "{\"client_id\": \"acme\", \"ticket_id\": \"ACME-9\", \"subject\": \"Lamp broken\","
                + " \"description\": \"Crushed box\", \"priority\": \"high\"}"));

        MockHttpServletResponse ticket = Api.ok(api.get("/tickets/ACME-9"));
        assertThat(Api.<String>read(ticket, "$.description")).isEqualTo("Crushed box");
        assertThat(Api.<String>read(ticket, "$.priority")).isEqualTo("high");
        MockHttpServletResponse urgent = Api.ok(api.patch("/tickets/ACME-9", "{\"priority\": \"urgent\"}"));
        assertThat(Api.<String>read(urgent, "$.priority")).isEqualTo("urgent");
        assertThat(Api.<String>read(urgent, "$.status")).isEqualTo("assigned");
        assertThat(api.patch("/tickets/ACME-9", "{}").getStatus()).isEqualTo(422);
        assertThat(api.patch("/tickets/ACME-9", "{\"priority\": \"asap\"}").getStatus()).isEqualTo(422);
        assertThat(api.post("/assign", "{\"client_id\": \"acme\", \"ticket_id\": \"ACME-10\", \"priority\": \"asap\"}")
                .getStatus()).isEqualTo(422);
    }

    @Test
    void halfDayLeaveOverTheApi() {
        MockHttpServletResponse morning = api.post("/agents/neha/leaves",
                "{\"start_date\": \"" + TODAY.plusDays(1) + "\", \"part\": \"morning\"}");
        MockHttpServletResponse twoDays = api.post("/agents/ravi/leaves", "{\"start_date\": \"" + TODAY.plusDays(1)
                + "\", \"end_date\": \"" + TODAY.plusDays(2) + "\", \"part\": \"afternoon\"}");
        MockHttpServletResponse unknown = api.post("/agents/ravi/leaves",
                "{\"start_date\": \"" + TODAY.plusDays(1) + "\", \"part\": \"evening\"}");

        assertThat(morning.getStatus()).isEqualTo(201);
        assertThat(Api.<String>read(morning, "$.part")).isEqualTo("morning");
        assertThat(Api.<String>read(Api.ok(api.get("/agents/neha/leaves")), "$[0].part")).isEqualTo("morning");
        assertThat(twoDays.getStatus()).isEqualTo(422);
        assertThat(unknown.getStatus()).isEqualTo(422);
        assertThat(Api.content(unknown)).contains("part");
    }

    @Test
    void assignIsClosedWhenNoKeyIsConfigured() {
        ApiKeyInterceptor noKey = new ApiKeyInterceptor("");
        assertThatThrownBy(() -> noKey.preHandle(new MockHttpServletRequest(), null, null))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.status()).isEqualTo(503));
    }

    @Test
    void errorsShareOneShape() {
        MockHttpServletResponse unknownClient = api.get("/clients/initech");
        MockHttpServletResponse assignUnknownClient =
                api.post("/assign", "{\"client_id\":\"initech\",\"ticket_id\":\"T-1\"}");
        MockHttpServletResponse unknownType =
                api.post("/assign", "{\"client_id\":\"acme\",\"ticket_id\":\"T-1\",\"ticket_type\":\"refund\"}");
        assertThat(List.of(assignUnknownClient.getStatus(), unknownType.getStatus())).containsExactly(404, 422);
        assertThat((List<String>) read(unknownType, "$.details.known_ticket_types")).containsExactly("claim");
        MockHttpServletResponse badInput = api.post("/clients", "{\"id\":\"Not A Slug\",\"name\":\"X\"}");
        MockHttpServletResponse duplicate = api.post("/clients", "{\"id\":\"acme\",\"name\":\"Acme\"}");

        assertThat(List.of(unknownClient.getStatus(), badInput.getStatus(), duplicate.getStatus()))
                .containsExactly(404, 422, 409);
        for (MockHttpServletResponse response : List.of(unknownClient, badInput, duplicate)) {
            Map<String, Object> body = read(response, "$");
            assertThat(body).containsOnlyKeys("error", "message", "details");
        }
    }

    @Test
    void assignmentLogFiltersByClientAndDate() {
        api.send("acme", 2);
        api.send("globex", 1);

        MockHttpServletResponse today = api.get("/assignments?client_id=acme&date=2026-12-07");
        MockHttpServletResponse tomorrow = api.get("/assignments?date=2026-12-08");

        List<String> names = read(today, "$[*].agent_name");
        List<String> reasons = read(today, "$[*].reason");
        assertThat(names).containsExactly("Asha", "Ravi");
        assertThat(reasons).allSatisfy(reason -> assertThat(reason).isNotBlank());
        assertThat(content(tomorrow)).isEqualTo("[]");
    }

    @Test
    void removedMemberStopsGettingTickets() {
        MockHttpServletResponse response = api.delete("/clients/acme/members/neha");
        List<String> members = read(response, "$.members[*].agent_id");
        assertThat(members).containsExactly("asha", "ravi");
        assertThat(api.send("acme", 3)).containsExactly("Asha", "Ravi", "Asha");
    }

    @Test
    void daysFollowLocalTimeNotUtc() {
        clock.moveTo(OffsetDateTime.parse("2026-12-08T00:30:00+05:30").toInstant());
        api.send("acme", 1);
        List<Object> log = read(api.get("/assignments?date=2026-12-08"), "$");
        assertThat(log).hasSize(1);
    }

    @Test
    void nobodyAvailableAnswers202AndTheTicketWaitsForASupervisor() {
        api.markLeave("vikram", TODAY);
        api.markLeave("asha", TODAY);

        MockHttpServletResponse waiting = api.post("/assign", "{\"client_id\":\"globex\",\"ticket_id\":\"G-1\"}");
        MockHttpServletResponse retried = api.post("/assign", "{\"client_id\":\"globex\",\"ticket_id\":\"G-1\"}");

        assertThat(List.of(waiting.getStatus(), retried.getStatus())).containsExactly(202, 202);
        Map<String, Object> body = read(waiting, "$");
        assertThat(body).containsEntry("ticket_id", "G-1").containsEntry("client_id", "globex")
                .containsEntry("status", "in_queue").containsKeys("message", "details");
        assertThat((String) read(api.get("/tickets/G-1"), "$.status")).isEqualTo("in_queue");
        assertThat(api.patch("/tickets/G-1", "{\"status\":\"in_progress\"}").getStatus()).isEqualTo(422);
    }

    @Test
    void theMainAppReadsAndChangesTicketStatus() {
        String ticketId = read(api.assign("acme"), "$.ticket_id");

        MockHttpServletResponse fresh = api.get("/tickets/" + ticketId);
        assertThat(fresh.getStatus()).isEqualTo(200);
        Map<String, Object> body = read(fresh, "$");
        assertThat(body).containsEntry("status", "assigned").containsEntry("agent_id", "asha")
                .containsEntry("client_id", "acme").containsKeys("assigned_at", "updated_at");

        MockHttpServletResponse started = api.patch("/tickets/" + ticketId, "{\"status\":\"in_progress\"}");
        assertThat(started.getStatus()).isEqualTo(200);
        assertThat((String) read(started, "$.status")).isEqualTo("in_progress");
        assertThat((String) read(api.get("/tickets/" + ticketId), "$.status")).isEqualTo("in_progress");
    }

    @Test
    void ticketsCarryTheirSubjectAndCustomer() {
        api.post("/assign", "{\"client_id\":\"acme\",\"ticket_id\":\"ACME-7\","
                + "\"subject\":\"Wrong size delivered\",\"customer\":\"Sneha Reddy\"}");

        Map<String, Object> ticket = read(api.get("/tickets/ACME-7"), "$");
        assertThat(ticket).containsEntry("subject", "Wrong size delivered").containsEntry("customer", "Sneha Reddy");
        assertThat(api.post("/assign", "{\"client_id\":\"acme\",\"ticket_id\":\"ACME-8\",\"subject\":\""
                + "x".repeat(201) + "\"}").getStatus()).isEqualTo(422);
    }

    @Test
    void badTicketStatusChanges() {
        String ticketId = read(api.assign("acme"), "$.ticket_id");

        MockHttpServletResponse skipAhead = api.patch("/tickets/" + ticketId, "{\"status\":\"closed\"}");
        MockHttpServletResponse unknownStatus = api.patch("/tickets/" + ticketId, "{\"status\":\"IN_PROGRESS\"}");
        MockHttpServletResponse noStatus = api.patch("/tickets/" + ticketId, "{}");
        MockHttpServletResponse unknownTicket = api.patch("/tickets/T-404", "{\"status\":\"in_progress\"}");

        assertThat(List.of(skipAhead.getStatus(), unknownStatus.getStatus(), noStatus.getStatus(),
                unknownTicket.getStatus(), api.get("/tickets/T-404").getStatus()))
                .containsExactly(422, 422, 422, 404, 404);
        assertThat((String) read(skipAhead, "$.message")).isEqualTo("A ticket can't go from Not started to Closed");
        assertThat((List<String>) read(unknownStatus, "$.details.allowed")).contains("in_progress");
    }
}
