package io.prosperr.assignment.web;

import static io.prosperr.assignment.support.TestTimes.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.TicketStatus;
import io.prosperr.assignment.service.AgentService;
import io.prosperr.assignment.service.ClientService;
import io.prosperr.assignment.service.LeaveService;
import io.prosperr.assignment.service.TeamService;
import io.prosperr.assignment.service.TicketService;
import io.prosperr.assignment.service.TicketTypeService;
import io.prosperr.assignment.service.UserService;
import io.prosperr.assignment.support.Api;
import io.prosperr.assignment.support.IntegrationTest;
import io.prosperr.assignment.support.Teams;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** The web UI with real sign-in, roles and CSRF, the way a browser uses it. */
class WebPagesTest extends IntegrationTest {

    @Autowired
    private TicketTypeService ticketTypes;

    @Autowired
    private TeamService teamService;

    @Autowired
    private UserService users;

    @Autowired
    private LoginUsers logins;

    @Autowired
    private ClientService clients;

    @Autowired
    private TicketService tickets;

    @Autowired
    private LeaveService leaves;

    @Autowired
    private AgentService agentService;


    private MockMvc browser;
    private LoginUser admin;
    private LoginUser ops;
    private Team claims;

    @BeforeEach
    void setUp() {
        browser = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        users.create("admin@example.com", "Ada", Role.ADMIN, "admin-pass-123");
        users.create("ops@example.com", "Olivia", Role.SUPERVISOR, "ops-pass-123");
        admin = (LoginUser) logins.loadUserByUsername("admin@example.com");
        ops = (LoginUser) logins.loadUserByUsername("ops@example.com");
        api.setUpDemo();
        claims = Teams.team(teamService, "Claims", ops.account().id(), null, "asha", "ravi", "vikram");
    }

    @Test
    void onlyTheManagerRemovesClientsAndAgents() throws Exception {
        browser.perform(post("/admin/agents/neha/deactivate").with(user(ops)).with(csrf()))
                .andExpect(status().isForbidden());
        browser.perform(post("/admin/clients/globex/delete").with(user(ops)).with(csrf()))
                .andExpect(status().isForbidden());

        browser.perform(post("/admin/agents/neha/deactivate").with(user(admin)).with(csrf()))
                .andExpect(redirectedUrl("/ops/agents/neha"));
        assertThat(agentService.get("neha").active()).isFalse();
        browser.perform(post("/admin/clients/globex/delete").with(user(admin)).with(csrf()))
                .andExpect(redirectedUrl("/ops/clients"));
        assertThat(clients.listAll()).hasSize(1);
    }

    @Test
    void everyPageWithAddAndRemoveControlsRenders() throws Exception {
        leaves.mark("asha", TODAY, null);
        for (String page : List.of("/ops/teams", "/ops/clients", "/ops/clients/acme", "/ops/agents/asha",
                "/ops/agents/neha", "/admin/users", "/admin/rules")) {
            browser.perform(get(page).with(user(admin))).andExpect(status().isOk());
        }
        browser.perform(get("/ops/teams").with(user(ops))).andExpect(status().isOk());
        browser.perform(get("/ops/agents/asha").with(user(ops))).andExpect(status().isOk());
    }

    @Test
    void teamsAndClientsAreChangedFromTheWeb() throws Exception {
        ticketTypes.create("refund", "Refund", 2);
        browser.perform(post("/ops/teams").param("name", "Refunds").with(user(ops)).with(csrf()))
                .andExpect(redirectedUrl("/ops/teams"));
        long refunds = teamService.listAll().stream().filter(t -> t.name().equals("Refunds")).findFirst()
                .orElseThrow().id();
        browser.perform(post("/ops/teams/" + refunds).param("name", "Refunds").param("agentIds", "neha", "ravi")
                        .param("leadIds", String.valueOf(ops.account().id())).param("ticketTypes", "refund")
                        .with(user(ops)).with(csrf()))
                .andExpect(redirectedUrl("/ops/teams"));
        assertThat(teamService.get(refunds).agentIds()).containsExactlyInAnyOrder("neha", "ravi");
        assertThat(teamService.get(refunds).ticketTypes()).containsExactly("refund");

        browser.perform(post("/ops/agents/neha/teams").param("teamIds", String.valueOf(claims.id()))
                        .with(user(ops)).with(csrf()))
                .andExpect(redirectedUrl("/ops/agents/neha"));
        assertThat(teamService.of("neha")).extracting(Team::name).containsExactly("Claims");

        assertThat(agentService.get("ravi").specialties()).containsExactly("refund");
        browser.perform(post("/ops/agents/asha/skills").param("skill.claim", "HANDLES")
                        .param("skill.refund", "NO").with(user(ops)).with(csrf()))
                .andExpect(redirectedUrl("/ops/agents/asha"));
        assertThat(agentService.get("asha").handles("refund")).isFalse();

        browser.perform(post("/admin/teams/" + refunds + "/delete").with(user(ops)).with(csrf()))
                .andExpect(status().isForbidden());
        browser.perform(post("/admin/teams/" + refunds + "/delete").with(user(admin)).with(csrf()))
                .andExpect(redirectedUrl("/ops/teams"));

        browser.perform(post("/ops/agents/ravi/clients").param("clientId", "globex").with(user(ops)).with(csrf()))
                .andExpect(redirectedUrl("/ops/agents/ravi"));
        assertThat(clients.idsOf("ravi")).containsExactlyInAnyOrder("acme", "globex");
        browser.perform(post("/ops/agents/ravi/clients/globex/remove").with(user(ops)).with(csrf()))
                .andExpect(redirectedUrl("/ops/agents/ravi"));
        assertThat(clients.idsOf("ravi")).containsExactly("acme");
    }

    @Test
    void aClientPageShowsWhoGetsTheNextTicket() throws Exception {
        String page = browser.perform(get("/ops/clients/acme").param("preview", "claim").with(user(ops)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).contains("round_robin: first in the rotation");
    }

    @Test
    void aDeletedLoginIsSignedOut() throws Exception {
        users.update(ops.account().id(), null, "Olivia", Role.SUPERVISOR, true);
        browser.perform(get("/ops").with(user(ops))).andExpect(status().isOk());
        users.delete(admin.account().id(), ops.account().id());
        browser.perform(get("/ops").with(user(ops))).andExpect(redirectedUrl("/login"));
    }

    @Test
    void pagesNeedASignIn() throws Exception {
        browser.perform(get("/ops")).andExpect(redirectedUrl("/login"));
        browser.perform(get("/login")).andExpect(status().isOk());
    }

    @Test
    void signInWithEmailAndPassword() throws Exception {
        MvcResult signedIn = browser.perform(formLogin("/login").user("OPS@example.com").password("ops-pass-123"))
                .andExpect(redirectedUrl("/")).andReturn();
        Cookie remembered = signedIn.getResponse().getCookie("remember-me");
        assertThat(remembered).isNotNull();
        browser.perform(get("/ops").cookie(remembered)).andExpect(status().isOk());
        browser.perform(formLogin("/login").user("ops@example.com").password("wrong-password"))
                .andExpect(redirectedUrl("/login?error"));

        users.update(ops.account().id(), null, "Olivia", Role.SUPERVISOR, false);
        browser.perform(formLogin("/login").user("ops@example.com").password("ops-pass-123"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void everyOpsPageShowsItsData() throws Exception {
        api.markLeave("neha", TODAY);
        api.send("acme", 2);

        assertThat(page("/ops", ops)).contains("Acme", "Globex", "On leave 07 Dec", "Off today");
        assertThat(page("/ops/clients", ops)).contains("Acme", "Round-robin");
        assertThat(page("/ops/clients/acme", ops)).contains("Asha", "Ravi", "Neha", "Add agent");
        assertThat(page("/ops/agents", ops)).contains("Vikram", "Every type");
        assertThat(page("/ops/agents/neha", ops)).contains("07 Dec", "Acme");
        assertThat(page("/ops/assignments?client=acme", ops)).contains("round_robin: first in the rotation");
        assertThat(page("/ops/try", ops)).contains("Send tickets");
    }

    @Test
    void onlyAdminsOpenTheRulesAndUsers() throws Exception {
        browser.perform(get("/admin/rules").with(user(ops))).andExpect(status().isForbidden());
        browser.perform(get("/admin/users").with(user(ops))).andExpect(status().isForbidden());
        assertThat(page("/admin/rules", admin)).contains("Ticket types and weights", "claim");
        assertThat(page("/admin/users", admin)).contains("ops@example.com", "Add a login");
        assertThat(page("/ops", ops)).doesNotContain("/admin/rules");
        assertThat(page("/ops", admin)).contains("/admin/rules");
    }

    @Test
    void formsNeedTheCsrfToken() throws Exception {
        browser.perform(post("/ops/clients").with(user(ops)).param("id", "initech").param("name", "Initech")
                        .param("strategy", "ROUND_ROBIN"))
                .andExpect(status().isForbidden());
    }

    @Test
    void opsRunTheDayFromTheScreens() throws Exception {
        assertThat(submit(form("/ops/clients").param("id", "initech").param("name", "Initech")
                .param("strategy", "LEAST_LOADED"), "/ops/clients")).isEqualTo("Added Initech. Open it to add agents.");
        submit(form("/ops/agents").param("id", "priya").param("name", "Priya").param("handles", "claim"),
                "/ops/agents");
        submit(form("/ops/clients/initech/members").param("agentId", "priya"), "/ops/clients/initech");
        assertThat(clients.get("initech").members()).extracting(m -> m.agent().name()).containsExactly("Priya");

        submit(form("/ops/agents/neha/leaves").param("start", TODAY.toString()).param("back", "/ops"), "/ops");
        submit(form("/ops/clients/acme/strategy").param("strategy", "LEAST_LOADED"), "/ops/clients/acme");
        assertThat(clients.get("acme").client().strategy()).isEqualTo(StrategyName.LEAST_LOADED);

        MvcResult tried = browser.perform(form("/ops/try").param("client", "acme").param("ticketType", "claim")
                .param("count", "4")).andExpect(redirectedUrl("/ops/try")).andReturn();
        List<?> results = (List<?>) tried.getFlashMap().get("results");
        assertThat(results).hasSize(4).allSatisfy(r -> assertThat(((TryResult) r).agent()).isIn("Asha", "Ravi"));
    }

    @Test
    void markingLeaveTodaySaysHowManyTicketsMoved() throws Exception {
        api.send("acme", 6);

        Object notice = submit(form("/ops/agents/neha/leaves").param("start", TODAY.toString()).param("back", "/ops"),
                "/ops");

        assertThat(notice).isEqualTo("Neha is on leave 07 Dec and gets no tickets then. "
                + "Not-started tickets: 2 tickets moved to someone else");
        api.send("globex", 1);
        submit(form("/ops/agents/asha/leaves").param("start", TODAY.toString()).param("back", "/ops"), "/ops");
        assertThat(submit(form("/ops/agents/vikram/leaves").param("start", TODAY.toString()).param("back", "/ops"),
                "/ops")).isEqualTo("Vikram is on leave 07 Dec and gets no tickets then. "
                        + "Not-started tickets: 1 ticket went to the Queue (nobody else is in)");
        assertThat(submit(form("/ops/agents/ravi/leaves").param("start", TODAY.plusDays(1).toString())
                .param("back", "/ops"), "/ops")).isEqualTo("Ravi is on leave 08 Dec and gets no tickets then");
    }

    @Test
    void brokenRulesComeBackAsMessages() throws Exception {
        MvcResult duplicate = browser.perform(form("/ops/clients").param("id", "acme").param("name", "Acme")
                .param("strategy", "ROUND_ROBIN")).andReturn();
        assertThat(duplicate.getFlashMap().get("error")).isEqualTo("Client 'acme' already exists");

        MvcResult outside = browser.perform(form("/ops/agents/ravi/leaves").param("start", TODAY.toString())
                .param("back", "https://example.org")).andReturn();
        assertThat(outside.getResponse().getRedirectedUrl()).isEqualTo("/ops");
    }

    @Test
    void tryItShowsWhenNobodyIsAvailable() throws Exception {
        api.markLeave("vikram", TODAY);
        api.markLeave("asha", TODAY);

        MvcResult tried = browser.perform(form("/ops/try").param("client", "globex").param("ticketType", "claim")
                .param("count", "1")).andReturn();

        TryResult result = (TryResult) ((List<?>) tried.getFlashMap().get("results")).getFirst();
        assertThat(result.agent()).isNull();
        assertThat(result.reason()).contains("Vikram (on leave 07 Dec)", "Asha (on leave 07 Dec)");
    }

    @Test
    void adminsManageLoginsAndRules() throws Exception {
        MvcResult added = browser.perform(post("/admin/users").with(user(admin)).with(csrf())
                .param("email", "priya@example.com").param("name", "Priya").param("role", "SUPERVISOR")
                .param("password", "priya-pass-1")).andReturn();
        assertThat(added.getFlashMap().get("notice")).isEqualTo("Priya can now sign in as priya@example.com");

        MvcResult demoted = browser.perform(post("/admin/users/{id}", admin.account().id())
                .with(user(admin)).with(csrf())
                .param("name", "Ada").param("role", "SUPERVISOR").param("active", "true")).andReturn();
        assertThat(demoted.getFlashMap().get("error")).isEqualTo("There must always be at least one active admin");

        MvcResult refund = browser.perform(post("/admin/ticket-types").with(user(admin)).with(csrf())
                .param("code", "refund").param("name", "Refund").param("weight", "2")).andReturn();
        assertThat(refund.getFlashMap().get("notice")).isEqualTo("Added the Refund ticket type");
    }

    @Test
    void anAgentLandsOnTheirOwnTickets() throws Exception {
        LoginUser asha = agentLogin("asha");
        String ashaTicket = assignAcme();
        String raviTicket = assignAcme();

        browser.perform(formLogin("/login").user("asha@example.com").password("agent-pass-123"))
                .andExpect(redirectedUrl("/"));
        browser.perform(get("/").with(user(asha))).andExpect(redirectedUrl("/me"));
        browser.perform(get("/").with(user(ops))).andExpect(redirectedUrl("/ops"));

        String myTickets = page("/me", asha);
        assertThat(myTickets).contains(ashaTicket, "Acme", "Not started", "Work on it", "My leave");
        assertThat(myTickets).doesNotContain(raviTicket, "/ops/clients");
    }

    @Test
    void anAgentMovesTheirTicketsAlong() throws Exception {
        LoginUser asha = agentLogin("asha");
        String ashaTicket = assignAcme();
        String raviTicket = assignAcme();

        MvcResult started = browser.perform(post("/me/tickets/{id}/status", ashaTicket).with(user(asha)).with(csrf())
                .param("status", "IN_PROGRESS")).andExpect(redirectedUrl("/me")).andReturn();
        assertThat(started.getFlashMap().get("notice")).isEqualTo(ashaTicket + " is now in progress");
        assertThat(tickets.get(ashaTicket).status()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(page("/me", asha)).contains("Not started", "In progress", "Waiting on customer", "Resolved today",
                "data-moves=\"WAITING_ON_CUSTOMER RESOLVED\"");
        assertThat(page("/ops/assignments", ops)).contains("In progress", "Not started");

        MvcResult notMine = browser.perform(post("/me/tickets/{id}/status", raviTicket).with(user(asha)).with(csrf())
                .param("status", "IN_PROGRESS")).andReturn();
        assertThat(notMine.getFlashMap().get("error")).isEqualTo("Ticket '" + raviTicket + "' not found");
        assertThat(tickets.get(raviTicket).status()).isEqualTo(TicketStatus.ASSIGNED);

        browser.perform(post("/me/tickets/{id}/status", ashaTicket).with(user(asha)).with(csrf())
                .param("status", "RESOLVED")).andExpect(redirectedUrl("/me"));
        assertThat(page("/me", asha)).contains("Resolved today", "Reopen", "<b>0</b> open");
    }

    @Test
    void anAgentAddsAndEndsTheirOwnLeave() throws Exception {
        LoginUser asha = agentLogin("asha");
        Leave ravisLeave = leaves.mark("ravi", TODAY.plusDays(3), null);

        MvcResult added = browser.perform(post("/me/leave").with(user(asha)).with(csrf())
                .param("start", TODAY.toString()).param("end", TODAY.plusDays(1).toString()))
                .andExpect(redirectedUrl("/me/leave")).andReturn();
        assertThat((String) added.getFlashMap().get("notice")).startsWith("You're on leave 07 Dec to 08 Dec");
        assertThat(page("/me/leave", asha)).contains("07 Dec to 08 Dec", "End now").doesNotContain("10 Dec");
        assertThat(api.send("acme", 2)).doesNotContain("Asha");

        long leaveId = leaves.upcoming("asha").getFirst().id();
        MvcResult ended = browser.perform(post("/me/leave/{id}/end", leaveId).with(user(asha)).with(csrf()))
                .andExpect(redirectedUrl("/me/leave")).andReturn();
        assertThat(ended.getFlashMap().get("notice")).isEqualTo("Leave ended. You get tickets again from today");
        assertThat(leaves.upcoming("asha")).isEmpty();

        MvcResult notMine = browser.perform(post("/me/leave/{id}/end", ravisLeave.id()).with(user(asha)).with(csrf()))
                .andReturn();
        assertThat(notMine.getFlashMap().get("error")).isEqualTo("Leave '" + ravisLeave.id() + "' not found");
        assertThat(leaves.upcoming("ravi")).hasSize(1);
    }

    @Test
    void agentsAndOpsStayOnTheirOwnPages() throws Exception {
        LoginUser asha = agentLogin("asha");

        browser.perform(get("/ops").with(user(asha))).andExpect(status().isForbidden());
        browser.perform(get("/ops/assignments").with(user(asha))).andExpect(status().isForbidden());
        browser.perform(get("/admin/users").with(user(asha))).andExpect(status().isForbidden());
        browser.perform(get("/me").with(user(ops))).andExpect(status().isForbidden());
        browser.perform(get("/me/leave").with(user(admin))).andExpect(status().isForbidden());
    }

    @Test
    void adminsCreateAgentLogins() throws Exception {
        assertThat(page("/admin/users", admin)).contains("Which agent", "Asha");

        MvcResult added = browser.perform(post("/admin/users").with(user(admin)).with(csrf())
                .param("email", "asha@example.com").param("name", "Asha").param("role", "AGENT")
                .param("agentId", "asha").param("password", "agent-pass-123")).andReturn();
        assertThat(added.getFlashMap().get("notice")).isEqualTo("Asha can now sign in as asha@example.com");
        assertThat(page("/admin/users", admin)).contains("Agent: Asha");

        MvcResult noAgent = browser.perform(post("/admin/users").with(user(admin)).with(csrf())
                .param("email", "x@example.com").param("name", "X").param("role", "AGENT")
                .param("agentId", "").param("password", "agent-pass-123")).andReturn();
        assertThat(noAgent.getFlashMap().get("error")).isEqualTo("Pick which agent this login is for");
    }

    @Test
    void opsAssignWaitingTicketsFromTheQueue() throws Exception {
        api.markLeave("vikram", TODAY);
        api.markLeave("asha", TODAY);
        String waiting = Api.read(api.post("/assign", "{\"client_id\":\"globex\",\"ticket_id\":\"G-1\","
                + "\"subject\":\"Parcel arrived damaged\",\"customer\":\"Priya Sharma\"}"), "$.ticket_id");

        String queue = page("/ops/queue", ops);
        assertThat(queue).contains(waiting, "Parcel arrived damaged", "Priya Sharma", "Nobody available",
                "Works for Globex", "Ravi (outside Globex)", "is waiting in the Queue", "Mark all as read");

        MvcResult assigned = browser.perform(post("/ops/queue/tickets/{id}/assign", waiting).with(user(ops))
                .with(csrf()).param("agentId", "ravi")).andExpect(redirectedUrl("/ops/queue")).andReturn();
        assertThat(assigned.getFlashMap().get("notice")).isEqualTo(waiting + " is now with Ravi");
        assertThat(page("/ops/queue", ops)).contains("Nothing waiting");
        assertThat(page("/ops/assignments", ops))
                .contains("assigned by hand by Olivia; Ravi doesn", "Parcel arrived damaged");

        browser.perform(post("/ops/queue/notifications/read").with(user(ops)).with(csrf()))
                .andExpect(redirectedUrl("/ops/queue"));
        assertThat(page("/ops/queue", ops)).doesNotContain("Mark all as read");
    }

    @Test
    void agentsCannotOpenTheQueueOrTheDashboard() throws Exception {
        LoginUser asha = agentLogin("asha");

        browser.perform(get("/ops/queue").with(user(asha))).andExpect(status().isForbidden());
        browser.perform(get("/ops").with(user(asha))).andExpect(status().isForbidden());
        assertThat(page("/ops", ops)).contains("/ops/queue", "Dashboard");
        assertThat(page("/ops", admin)).contains("Dashboard", "Manager");
    }

    @Test
    void theDashboardShowsWhoHasWhichTicketsFromWhichClients() throws Exception {
        List<String> acme = List.of(assignAcme(), assignAcme(), assignAcme());
        String globex = Api.read(Api.ok(api.assign("globex")), "$.ticket_id");
        tickets.changeOwnStatus("asha", acme.get(0), TicketStatus.IN_PROGRESS);

        assertThat(page("/ops", ops)).contains("Teams", "No team yet", "Load today", "Asha", "Ravi", "Neha", "Vikram",
                acme.get(0), acme.get(1), acme.get(2), globex, "In progress", "Not started");

        MvcResult moved = browser.perform(post("/ops/tickets/{id}/reassign", acme.get(0)).with(user(ops))
                .with(csrf()).param("agentId", "neha")).andExpect(redirectedUrl("/ops")).andReturn();
        assertThat(moved.getFlashMap().get("notice")).isEqualTo(acme.get(0) + " is now with Neha");
    }

    @Test
    void halfDayLeaveFromTheForms() throws Exception {
        LoginUser neha = agentLogin("neha");
        MvcResult own = browser.perform(post("/me/leave").with(user(neha)).with(csrf())
                .param("start", TODAY.plusDays(1).toString()).param("part", "AFTERNOON"))
                .andExpect(redirectedUrl("/me/leave")).andReturn();
        assertThat(own.getFlashMap().get("notice")).asString().startsWith("You're on leave 08 Dec (afternoon).");

        submit(form("/ops/agents/ravi/leaves").param("start", TODAY.plusDays(2).toString()).param("part", "MORNING")
                .param("back", "/ops/agents/ravi"), "/ops/agents/ravi");
        assertThat(page("/ops/agents/ravi", ops)).contains("09 Dec (morning)", "Afternoon (from 1 pm)");
        assertThat(page("/ops", ops)).contains("Afternoon", "Morning");
    }

    @Test
    void anAgentIsPutInTeamsFromTheirPage() throws Exception {
        MvcResult saved = browser.perform(post("/ops/agents/neha/teams").with(user(admin)).with(csrf())
                .param("teamIds", String.valueOf(claims.id())))
                .andExpect(redirectedUrl("/ops/agents/neha")).andReturn();

        assertThat(saved.getFlashMap().get("notice")).isEqualTo("Saved. Their teams' leads hear about them first");
        assertThat(page("/ops", ops)).contains("Claims", "Led by Olivia");
        assertThat(page("/ops/agents", ops)).contains("Claims").doesNotContain("No team");
        assertThat(page("/ops/agents/neha", ops)).contains("Ticket types", "Helps out");
        MvcResult cleared = browser.perform(post("/ops/agents/neha/teams").with(user(ops)).with(csrf()))
                .andExpect(redirectedUrl("/ops/agents/neha")).andReturn();
        assertThat(cleared.getFlashMap().get("notice")).isEqualTo("No team now. Alerts about them go to the managers");
    }

    @Test
    void anAgentWorksATicketOnItsPageAndTheSupervisorSeesIt() throws Exception {
        LoginUser asha = agentLogin("asha");
        String ticket = assignAcme();
        String page = "/me/tickets/" + ticket;

        assertThat(page(page, asha)).contains(ticket, "Sub-tasks", "Notes", "Normal priority", "Why: round_robin");
        submitAs(asha, post(page + "/subtasks").param("title", "Call the courier"), page);
        long subtask = jdbc.queryForObject("select id from subtasks", Long.class);
        submitAs(asha, post("/me/subtasks/{id}/toggle", subtask).param("ticketId", ticket), page);
        submitAs(asha, post(page + "/notes").param("body", "Courier says it was dropped"), page);
        submitAs(asha, post(page + "/priority").param("priority", "URGENT"), page);
        assertThat(page(page, asha)).contains("1 of 1 done", "Courier says it was dropped", "Urgent priority");
        assertThat(page("/me", asha)).contains("1/1", "1 note", "Urgent");

        String sams = "/ops/tickets/" + ticket;
        assertThat(page(sams, ops)).contains("Call the courier", "Courier says it was dropped", "&larr; Dashboard")
                .doesNotContain("Add a sub-task");
        submitAs(ops, post(sams + "/notes").param("body", "Offer a replacement"), sams);
        assertThat(page(page, asha)).contains("Offer a replacement", "Supervisor");
        assertThat(page("/ops", ops)).contains(sams);

        LoginUser ravi = agentLogin("ravi");
        browser.perform(get(page).with(user(ravi))).andExpect(status().isNotFound());
        browser.perform(get(sams).with(user(asha))).andExpect(status().isForbidden());
    }

    @Test
    void supervisorsSeeEveryTicketOnTheBoardAndAgentsDoNot() throws Exception {
        String ticket = assignAcme();

        assertThat(page("/ops/board", ops)).contains("Waiting in the Queue", "Resolved today", ticket,
                "/ops/tickets/" + ticket, "Everyone");
        assertThat(page("/ops/board?team=all&agent=neha", ops)).contains("Board").doesNotContain(ticket);
        assertThat(page("/ops", admin)).contains("/ops/board");
        browser.perform(get("/ops/board").with(user(agentLogin("asha")))).andExpect(status().isForbidden());
    }

    private void submitAs(LoginUser who, MockHttpServletRequestBuilder form, String redirectsTo) throws Exception {
        MvcResult result = browser.perform(form.with(user(who)).with(csrf())).andExpect(redirectedUrl(redirectsTo))
                .andReturn();
        assertThat(result.getFlashMap().get("error")).isNull();
    }

    @Test
    void anAgentAsksForAHandoverAndOpsApprove() throws Exception {
        LoginUser neha = agentLogin("neha");
        api.send("acme", 2);
        String ticket = assignAcme();
        tickets.changeOwnStatus("neha", ticket, TicketStatus.IN_PROGRESS);
        assertThat(page("/me/tickets/" + ticket, neha)).contains("Ask to hand it over");

        MvcResult asked = browser.perform(post("/me/tickets/{id}/handover", ticket).with(user(neha)).with(csrf())
                .param("reason", "Need to leave early").param("back", "/me/tickets/" + ticket))
                .andExpect(redirectedUrl("/me/tickets/" + ticket)).andReturn();
        assertThat(asked.getFlashMap().get("notice"))
                .isEqualTo("Asked your supervisor to hand over " + ticket + ". Keep it until they decide");
        assertThat(page("/me", neha)).contains("Hand-over asked");
        assertThat(page("/me/tickets/" + ticket, neha))
                .contains("Hand-over: Waiting for your supervisor")
                .doesNotContain("Ask to hand it over");
        assertThat(page("/ops/queue", ops)).contains("Need to leave early", "Let the client");

        long requestId = jdbc.queryForObject("select id from handover_requests", Long.class);
        MvcResult approved = browser.perform(post("/ops/queue/handovers/{id}/approve", requestId).with(user(ops))
                .with(csrf()).param("ticketId", ticket).param("agentId", "")).andReturn();
        assertThat((String) approved.getFlashMap().get("notice")).startsWith("Approved. " + ticket + " is now with ");
        assertThat(page("/me", neha)).doesNotContain(ticket);
    }

    @Test
    void opsSeeWhoIsTheLastOneIn() throws Exception {
        api.markLeave("asha", TODAY);

        assertThat(page("/ops/agents/vikram", ops)).contains("Vikram is the last one in today for Globex");
        assertThat(page("/ops", ops)).contains("Last one in");
    }

    @Test
    void agentsSeeWhatTheirTicketsAreAbout() throws Exception {
        LoginUser asha = agentLogin("asha");
        api.post("/assign", "{\"client_id\":\"acme\",\"ticket_id\":\"ACME-1\","
                + "\"subject\":\"Charged twice for one order\",\"customer\":\"Rahul Verma\"}");

        assertThat(page("/me", asha)).contains("ACME-1", "Charged twice for one order", "Rahul Verma");
    }

    private LoginUser agentLogin(String agentId) {
        String name = Character.toUpperCase(agentId.charAt(0)) + agentId.substring(1);
        users.createAgentLogin(agentId + "@example.com", name, agentId, "agent-pass-123");
        return (LoginUser) logins.loadUserByUsername(agentId + "@example.com");
    }

    private String assignAcme() {
        return Api.read(Api.ok(api.assign("acme")), "$.ticket_id");
    }

    private String page(String path, LoginUser who) throws Exception {
        return browser.perform(get(path).with(user(who)).accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private MockHttpServletRequestBuilder form(String path) {
        return post(path).with(user(ops)).with(csrf());
    }

    private Object submit(MockHttpServletRequestBuilder form, String redirectsTo) throws Exception {
        MvcResult result = browser.perform(form).andExpect(redirectedUrl(redirectsTo)).andReturn();
        assertThat(result.getFlashMap().get("error")).as("error message").isNull();
        return result.getFlashMap().get("notice");
    }
}
