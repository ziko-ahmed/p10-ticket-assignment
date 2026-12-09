package io.prosperr.assignment.support;

import com.jayway.jsonpath.JsonPath;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Drives the JSON API over HTTP, the way the main app does: every request carries the API key. */
public final class Api {

    public static final String KEY = "test-key";

    private static final Map<String, List<String>> DEMO_CLIENTS = Map.of(
            "acme", List.of("asha", "ravi", "neha"),
            "globex", List.of("vikram", "asha"));

    private final MockMvc mvc;
    private final String key;

    private Api(MockMvc mvc, String key) {
        this.mvc = mvc;
        this.key = key;
    }

    public static Api of(ApplicationContext context) {
        return new Api(MockMvcBuilders.webAppContextSetup((WebApplicationContext) context).build(), KEY);
    }

    /** The same API, but every request leaves the key out. */
    public Api withoutKey() {
        return new Api(mvc, null);
    }

    public void setUpDemo() {
        for (String agentId : List.of("asha", "ravi", "neha", "vikram")) {
            ok(post("/agents", Json.object("id", agentId, "name", title(agentId))));
        }
        for (String clientId : List.of("acme", "globex")) {
            ok(post("/clients", Json.object("id", clientId, "name", title(clientId))));
            for (String agentId : DEMO_CLIENTS.get(clientId)) {
                ok(post("/clients/" + clientId + "/members", Json.object("agent_id", agentId)));
            }
        }
    }

    public MockHttpServletResponse assign(String clientId) {
        return assign(clientId, "claim");
    }

    public MockHttpServletResponse assign(String clientId, String ticketType) {
        String body = Json.object(
                "client_id", clientId, "ticket_id", UUID.randomUUID().toString(), "ticket_type", ticketType);
        return perform(MockMvcRequestBuilders.post("/assign")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    public List<String> send(String clientId, int tickets) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < tickets; i++) {
            names.add(read(ok(assign(clientId)), "$.agent_name"));
        }
        return names;
    }

    public long markLeave(String agentId, LocalDate day) {
        MockHttpServletResponse response =
                ok(post("/agents/" + agentId + "/leaves", Json.object("start_date", day.toString())));
        Number id = read(response, "$.id");
        return id.longValue();
    }

    public void endLeave(long leaveId) {
        ok(delete("/leaves/" + leaveId));
    }

    public void useStrategy(String clientId, String strategy) {
        ok(patch("/clients/" + clientId, Json.object("strategy", strategy)));
    }

    public MockHttpServletResponse get(String path) {
        return perform(MockMvcRequestBuilders.get(path));
    }

    public MockHttpServletResponse post(String path, String json) {
        return perform(MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    public MockHttpServletResponse patch(String path, String json) {
        return perform(MockMvcRequestBuilders.patch(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    public MockHttpServletResponse delete(String path) {
        return perform(MockMvcRequestBuilders.delete(path));
    }

    public static MockHttpServletResponse ok(MockHttpServletResponse response) {
        if (response.getStatus() >= 300) {
            throw new AssertionError("HTTP " + response.getStatus() + ": " + content(response));
        }
        return response;
    }

    public static <T> T read(MockHttpServletResponse response, String jsonPath) {
        return JsonPath.read(content(response), jsonPath);
    }

    public static String content(MockHttpServletResponse response) {
        try {
            return response.getContentAsString(StandardCharsets.UTF_8);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private MockHttpServletResponse perform(MockHttpServletRequestBuilder request) {
        if (key != null) {
            request.header("X-API-Key", key);
        }
        try {
            return mvc.perform(request).andReturn().getResponse();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String title(String id) {
        return Character.toUpperCase(id.charAt(0)) + id.substring(1);
    }
}
