# Project Doc

> **Living doc.** Every work session updates the status, decisions and changelog here.
> Owner: Ziko · Tech lead: Ayush · Product: Harshita · Started 7 Dec 2026 · Last updated 8 Dec 2026
> What it does: [`PRODUCT.md`](PRODUCT.md) · How to demo it: [`DEMO.md`](DEMO.md) · How to run it: [`../README.md`](../README.md)

## 1. Where it stands

**Rounds 1 to 3 of 5 are done, plus the mentor's hierarchy and dashboard.** Manager, supervisor and agent screens work, every edge case in `PRODUCT.md` §6 has a test, and the demo script runs D1 to D13 end to end.

- **Verified on Ziko's Mac:** the backend (`./mvnw verify`, Java 25).
- **Verified only in Claude's workspace (Java 21 + Postgres 16):** everything, including add/change/remove, Teams, the late-start rule, `/health`, the webhook and the next-ticket preview: teams and specialists: all 178 tests, and the hands-free demo with a real restart. **Next step: `./mvnw verify` on the Mac.**

| Round | What | Status |
|---|---|---|
| 1 | Sign-in, staff and admin screens, API key on every JSON call | ✅ |
| 2 | Agent portal: agent logins, My tickets with status, My leave, `GET`/`PATCH /tickets` | ✅ |
| 3 | The Queue (`202`), notifications, hand-overs, tickets moving on leave, the last-one-in warning, ticket subjects | ✅ |
| 3b | Mentor feedback: hierarchy (manager → supervisors → agents), escalation, the dashboard | ✅ |
| 4 | Slack alert (E5), change history (E6), weights (E13, only after Harshita agrees) | ⬜ |
| 5 | Deploy to Render + Neon (E4), the one-page note (R9), demo rehearsal | ⬜ |

## 2. Requirements

| ID | What | Status |
|---|---|---|
| R1 | Supervisors add and remove agents per client, and mark leave (one day or a range) | ✅ |
| R2 | The main app sends a client and ticket, and gets the agent back | ✅ |
| R3 | Nobody on leave gets tickets | ✅ |
| R4 | Two methods: round-robin and one of our own (least-loaded) | ✅ |
| R5 | Supervisors choose the method per client, and can change it | ✅ |
| R6 | Every assignment is logged: ticket, agent, time, reason | ✅ (failed attempts and moves too) |
| R7 | Something stands in for the main app | ✅ the Try it page and `scripts/demo.py` |
| R8 | Data survives a restart | ✅ |
| R9 | One-page note: how method 2 works, why, assumptions, what's next | ✅ `NOTE.md` |
| E1 | Logins with roles (manager, supervisor, agent); the main app uses a key | ✅ |
| E2 | Ticket types: who handles what, and weights | ✅ |
| E3 | Simple UI that works on phone and desktop | ✅ |
| E4 | Demo deployed on Render + Neon | ⬜ |
| E5 | Slack alert when nobody is available | ⬜ (in-app notifications work) |
| E6 | Change history | ⬜ |
| E7 | Warn before leave leaves a client with nobody (never block) | ✅ |
| E8 | Leave from Google Calendar | Later |
| E9 | Agent portal | ✅ |
| E10 | Move tickets off someone on leave | ✅ |
| E11 | A Queue for supervisors when nobody is available | ✅ |
| E12 | Ticket status and supervisor-approved hand-overs | ✅ |
| S1 | Stretch: half-day leave | ✅ morning or afternoon, split at 1 pm |
| S2 | Stretch: tickets assigned per agent per day | ✅ on the dashboard, last 7 days |
| E15 | Agent board: Kanban, description, priority, sub-tasks, notes | ✅ |
| E14 | Mentor: a dashboard where supervisors see everything (who has which tickets, who is on leave) and a hierarchy | ✅ |
| E16 | Full add/change/remove for clients, agents, teams, logins, ticket types, leave | ✅ |
| E17 | `GET /health`, owner-change webhook, "who gets the next ticket?" preview | ✅ |
| E18 | Teams like a normal org: many-to-many agents, leads, managers; teams by kind of work make their agents specialists | ✅ |
| E13 | Weights: agent capacity, client weight | ⬜ needs a product yes (Q18) |

Demo steps D1 to D13: all ✅ (automated tests). `DEMO.md` Part 1 follows the brief's 7-step demo check, in its order.

## 3. Open questions

What we built on while waiting is in the last column. If the answer differs, it's a setting or a small change.

| # | Question | Who | What we assumed |
|---|---|---|---|
| Q14 | How do we learn which tickets are still open? | Ayush | The main app reports status with `PATCH /tickets/{id}`. Agents can also set it in the portal |
| Q15 | Java conventions, formatter, where to host | Ayush | Java 25, Maven, `io.prosperr.assignment`, Render + Neon |
| Q16 | When nobody is free: may a supervisor pick outside the client? Escalation? | Harshita | Outside the client is allowed and logged. Escalation to the manager after 15 minutes (a setting) |
| Q17 | Can a supervisor re-assign a started ticket with no request? When do tickets move for leave booked ahead? | Harshita | Yes, logged as "no request". On the morning the leave starts |
| Q18 | Weights, or "split equally"? | Harshita, Ayush | Equal split. Weights designed but not built |
| Q19 | How do we tell the main app the owner changed? | Ayush | A webhook to `OWNER_CHANGE_WEBHOOK_URL` with `{ticket_id, client_id, agent_id, status, reason, changed_at}`. `GET /tickets/{id}` stays the truth |
| Q20 | Should a supervisor only act on their own team's tickets? | Harshita | No: any supervisor can act on anything. Alerts go to the right one first |

Other assumptions: "today" is IST; the main app sends a unique ticket ID and retries with the same one; round-robin order is the order agents were added.

## 4. Decisions

| ID | Decision | Why |
|---|---|---|
| DEC-002 | Leave is per person and covers all their clients | One person, one calendar |
| DEC-003 | Round-robin position comes from the client's last assignment, not a stored counter | One source of truth, survives restarts and roster changes |
| DEC-004 | Method 2 = least-loaded today across all clients, counting weighted work. A tie goes to whoever waited longest | Fair for shared agents. "Fewest open tickets" would reward slowness |
| DEC-006 | Ending leave cancels it if it hasn't started, or cuts it to yesterday | Past days stay true |
| DEC-011 | Nobody free handles the type → anyone free, flagged in the reason | Tickets keep moving |
| DEC-014 | Leave is stored as dates only, never the reason | Personal data we don't need |
| DEC-017 | Clients, agents and ticket types use short readable IDs (`acme`, `asha`) | Easy to read in logs and URLs |
| DEC-018 | Each assignment runs in one transaction with the client's row locked. A ticket ID is assigned once; a retry gets the same answer | Two tickets at once can't both go to the same "next" agent |
| DEC-020 | Java + Spring Boot | Ayush's call |
| DEC-022 | Postgres everywhere (Docker locally, Neon deployed), Flyway for the schema | One database, no surprises at deploy |
| DEC-025 | Nobody free → the Queue (`202`), supervisors told. Leave is never blocked | A person decides when rules can't. A sick person is never blocked |
| DEC-026 | Not-started tickets move on leave. Started ones need a supervisor's OK. Agents never re-assign | No surprises mid-work |
| DEC-029 | Roles: manager (stored as `ADMIN`), supervisor, agent. The first manager comes from `.env`. There's always an active manager | No public sign-up, no lock-out |
| DEC-030 | Every JSON call needs the API key. People use the web pages | The JSON API is for machines |
| DEC-032 | Ticket status lives here. Agents set it in the portal, the main app with `PATCH` | Moving tickets needs to know what's started |
| DEC-033 | One login per agent, and an agent login can't change role | A login is tied to one person's work |
| DEC-034 | When a ticket changes owner, the old log row becomes "moved" and a new row says who and why. Moved work counts for the new owner | The log reads as the ticket's story |
| DEC-035 | ~~Supervisors per agent~~ Replaced by DEC-037 | |
| DEC-036 | Tickets move at once for leave starting today, and hourly for leave booked ahead | Works even after a restart |
| DEC-037 | ~~No supervisor role, ops do it~~ Replaced by DEC-039 | |
| DEC-038 | Tickets carry an optional subject and customer, sent by the main app and shown wherever a ticket is | People recognise tickets by what they're about, not by an ID |
| DEC-039 | ~~Each agent has at most one supervisor~~ Replaced by DEC-057. Hierarchy: manager → supervisors → agents. Teams are people, not clients. The ops role became supervisor (Flyway `V6`) | The mentor asked for a hierarchy. Supervisors do what ops did, so no fourth role |
| DEC-040 | Alerts follow the hierarchy: a waiting ticket → the supervisors of that client's agents; a hand-over → the agent's supervisor; nobody to tell → the manager. Any supervisor may still act on anything | The right person hears first, and nothing gets stuck behind one person |
| DEC-041 | Escalation: a ticket in the Queue or an undecided hand-over goes to the manager after 15 minutes (`ESCALATE_AFTER_MINUTES`), once per wait, checked every minute | Someone senior hears when nothing happens, without a flood of repeats |
| DEC-042 | One dashboard replaces the Today and Who has what pages: numbers, clients, load, leave this week, teams | The mentor asked for one place to see everything |
| DEC-043 | Half-day leave: whole day, morning or afternoon, split at `MIDDAY` (1 pm). A half day is one date. Everything that picks or moves tickets asks `AwayNow` (who is away at this moment) instead of "who has leave today" | Brief stretch goal. One place decides availability, so picking, moving and the dashboard always agree |
| DEC-045 | Pages people watch (Dashboard, Queue, Assignments, My tickets, Clients, Agents) refresh themselves every 4 seconds (`static/app.js`), and pause while someone is using a form | A supervisor sees new tickets and leave without reloading; the hands-free demo needs it |
| DEC-046 | Remember-me: people stay signed in for a week, across restarts (`REMEMBER_ME_KEY`) | A restart shouldn't sign everyone out mid-shift (or mid-demo) |
| DEC-047 | Agents work their tickets here, on a Kanban board with a page per ticket | Ziko's call: the board is the agent's main tool |
| DEC-048 | Priority (low, normal, high, urgent) comes from the main app and can be changed by the main app, the ticket's agent or a supervisor. It only sorts the board and never affects who gets a ticket | The brief's two methods stay exactly as specified and easy to explain |
| DEC-049 | Only the ticket's agent edits its sub-tasks (supervisors read them). Notes come from the agent and supervisors. Both stay with the ticket when it changes owner | The checklist is the agent's plan; the next owner sees what was done |
| DEC-050 | Two boards: agents see only their own tickets; supervisors and the manager get `/ops/board` with every ticket, filters, and a Queue lane. Supervisors don't drag cards: status stays the agent's | Focus and privacy for agents; the full picture for leads, which the mentor asked for; nobody cherry-picks tickets |
| DEC-051 | Only unused things are deleted; anything with tickets or log rows is deactivated and can come back. Removing is manager-only | The log must always read true. Removing is rare and hard to undo |
| DEC-052 | Deactivating an agent or removing them from a client moves their not-started tickets (like leave). Refused while they have started ones, or while a client has open ones | No ticket is left with someone who will never see it |
| DEC-053 | ~~A team is a supervisor and their agents~~ Replaced by DEC-057. Each supervisor may report to one manager (`users.manager_id`), who gets that team's escalations; none set → every manager | The mentor's hierarchy, one level up |
| DEC-054 | Least loaded counts a late starter level with the least busy colleague who was in when they arrived (`agents.back_at`, morning leave, new to any client) | Counting from zero flooded someone back from leave. `LeastLoaded.java` changed, at Ziko's request |
| DEC-055 | Owner-change webhook: sent after commit, off the request thread, three tries, then logged. Only changes after the first assignment. Secret in its own header, never the API key | Best effort; the main app can always ask `GET /tickets/{id}` |
| DEC-056 | Tickets are created only by the main app. Try it and the scripts are stand-ins for it | The brief: this service assigns, it doesn't create |
| DEC-057 | Teams are named groups (`teams`, `team_agents`, `team_leads`, `team_managers`, `team_ticket_types`, `team_clients`). Anyone can be in several. Replaces `agents.supervisor_id` and `users.manager_id` (DEC-039, DEC-053) | Ziko: "like any normal org" |
| DEC-058 | ~~Teams don't route~~ Replaced by DEC-061. Teams decide alerts, escalations and views | |
| DEC-059 | Skill per type: specialist, handles, no (`agent_specialties`). Specialists free → only them; else generalists; else anyone free, flagged | Specialists first without starving a type when they're out. Existing ticks became "handles", so routing didn't change on upgrade |
| DEC-061 | A team handles ticket types and its agents are specialists in them (`agent_specialties` is now a view over teams). Per agent, only "helps out with" types are set | Mentor (9 Dec): teams should be by kind of work (claims, refunds, tax, bugs), not just groups of agents |
| DEC-060 | Leads are supervisors, managers are managers. A role change or deletion removes them from their teams | Keeps three roles; nobody leads a team they can't act for |
| DEC-044 | Load today and tickets per day count a moved ticket for its new owner only, like least loaded does | The dashboard's numbers match the counts in every pick's reason |

Retired: the Python prototype (DEC-016, DEC-021) proved the design and was removed once the Java version passed the same demo. The 409 for "nobody available" (DEC-007) became the Queue.

## 5. How the code is laid out

It's a ticket assigner, but it serves four kinds of people plus a machine, so it has a few areas. Spring's usual layout gives each its own small files; most are under 100 lines.

```
src/main/java/io/prosperr/assignment/
├── domain/       the rules in plain Java: Ticket, TicketStatus, Leave, DateRange, Availability (who's free)
│   └── port/     what the rules need from storage (interfaces)
├── strategy/     the two methods: RoundRobin, LeastLoaded
├── service/      one class per job: AssignmentService (every change of owner), LeaveService, TicketMoves,
│                 QueueService (the Queue, hand-overs), DashboardService,
│                 EscalationService, TicketService, UserService, NotificationService (who hears what)…
├── persistence/  Postgres through JPA: entities and the port implementations
├── api/          the JSON API for the main app
├── web/          the web pages (one controller per area: DashboardPage, AgentPages, TeamPages, RemovalPages…)
└── config/       wiring: security, the clock, the hourly ticket check, the escalation check, the webhook
src/main/resources/
├── db/migration/ the schema, V1 to V11 (never edit one that has run; add a new one)
├── templates/    one HTML page per screen, plus layout.html
└── static/       app.css
src/test/…        the tests, same folders
scripts/demo.py   the demo: setup, then the whole demo hands-free
scripts/live.py   keeps tickets coming during a demo
```

**Rules the build checks** (`ArchitectureTest`): `domain/` and `strategy/` never use Spring or the database; `api/` and `web/` never touch storage directly, and never depend on each other.

**Conventions:** constructor injection; records for data; few comments (say *why*, not *what*); lines up to 120 characters; imports sorted. Forms post, redirect, then show a message (`web/Flash`). The clock is always injected, so tests can set "today".

**Adding things:**
- *A third method:* a class in `strategy/`, a value in `StrategyName`, one line in `config/AppConfig`.
- *A schema change:* a new `V12__….sql` in `db/migration/`.
- *A page:* a controller in `web/`, a template, a test in `WebPagesTest`.

## 6. Working on it

- **Ziko's preferences:** ask before deleting anything; don't touch `strategy/LeastLoaded.java` unless he asks (he did on 8 Dec, for DEC-054); say exact file names; keep docs and code simple; update this doc every session. Save files directly, he'll say if he edited something.
- **Running:** Java 25 + Docker Desktop. `./mvnw verify` runs all tests, `./mvnw spring-boot:run` starts the app. Port busy: `kill $(lsof -ti tcp:8080)`.
- **zsh** doesn't treat a pasted `#` as a comment, so keep shell snippets comment-free.
- **If an AI workspace can't reach Maven Central:** Ziko runs `./mvnw -q dependency:copy-dependencies -DoutputDirectory=target/libs` and shares the jars. Compile with `javac --release 21 -parameters`, and run the tests with a small JUnit Jupiter launcher against any Postgres (`TEST_DATABASE_URL`). Name the output folders `target/classes` and `target/test-classes` so `ArchitectureTest` can tell main from test code.
- **Thymeleaf gotchas:** call record accessors as methods (`${agent.name()}`); apostrophes inside `th:text` literals break, so reword; an apostrophe in output is written as `&#39;` (tests must allow for that); table-row forms use `th:attr="form=..."`.

## 7. Changelog

- **9 Dec, teams by kind of work (mentor feedback):** a team's ticket types make its agents specialists (DEC-061, Flyway `V11`). Agent page: specialties shown from teams; other types are "helps out" or not. Reasons group "doesn't handle" skips. Demo grows to 10 agents, 4 types (claim, refund, tax, bug), 3 supervisors (Kiran new) and 4 teams: Claims, Refunds, Tax, Bug fixes. `scripts/upgrade_teams.py` brings an older demo database up to it. New `docs/ER.md` and `docs/ER_AND_FLOW.html`. 180 tests.

- **8 Dec, teams and specialists:** teams are now real groups: any agents, leads and managers, covering some ticket types or clients, and anyone can be in several (DEC-057). Alerts and escalations follow the teams that cover the ticket (DEC-058). Each agent is a specialist, generalist or not used per ticket type, and specialists get their type first (DEC-059). Teams page rebuilt; agent page has Ticket types and Teams; `/teams` API and agent `specialties`. Each supervisor's old group became a team on upgrade, with their manager. Demo: Acme Claims, Globex & Initech Claims and Refunds (teams split by client, 9 Dec), a second manager (Dev), and Extra 6. Flyway `V10`. 178 tests.

- **8 Dec, add/change/remove:** clients, agents, logins and ticket types can be renamed, deactivated, brought back, or deleted if unused (manager only, DEC-051). Moving or deactivating an agent moves their not-started tickets (DEC-052). New **Teams** page; supervisors report to a manager, who gets their escalations (DEC-053). Login email and leave dates can be changed. Least loaded no longer floods late starters (DEC-054). `GET /health`, an optional owner-change webhook (DEC-055) and **Who gets the next ticket?** on each client page. JSON API: `PATCH /clients/{id}`, `DELETE` for clients, agents, ticket types. Demo step 5 now sends Ravi two Initech refunds first, so least loaded visibly differs from round-robin. Flyway `V9`. `api/ChangeStrategyRequest.java` is no longer used. 169 tests.

- **8 Dec, supervisors' board:** `/ops/board` (Board in the menu) shows every ticket and who has it: the Queue first, then the four columns, with filters by team, agent and client (a supervisor starts on their own team) and amber rings for agents on leave (DEC-050). Agents still see only their own. The hands-free demo shows it. 147 tests.
- **8 Dec, agent board:** My tickets is now a Kanban board: drag cards between Not started, In progress, Waiting on customer and Resolved today (only to columns the ticket may go to). Each ticket has a page with its description, priority, a checklist of sub-tasks and notes between the agent and supervisors (DEC-047 to DEC-049). The main app can send `description` and `priority`, and change the priority later. Supervisors open tickets from the dashboard. The demo shows it all. Flyway `V8`. 141 tests.
- **8 Dec, hands-free demo:** `scripts/demo.py` now plays the whole demo by itself at a readable pace: the brief's 7 steps (it stops and restarts the service itself in step 7), then the extras, with a caption per step. Pages refresh themselves (DEC-045), and people stay signed in across restarts (DEC-046). The old step-by-step D1–D13 script is gone; `DemoFlowTest` still checks D1–D13 on every build. 132 tests.
- **8 Dec, brief complete:** the one-page note (`NOTE.md`). `DEMO.md` Part 1 now follows the brief's 7-step demo check in order, rehearsed in the browser with a real restart. Stretch goals done: **half-day leave** (morning or afternoon, DEC-043, Flyway `V7`) and **tickets per agent per day** on the dashboard. Load counts fixed so a moved ticket counts once, for its new owner (DEC-044). 132 tests.
- **8 Dec, live tickets:** `scripts/live.py` keeps sending realistic tickets to random clients during a demo (every 8 seconds by default), so the dashboard moves on its own. Its ticket numbers start at 5001, so they never clash with Try it, and a re-run carries on where the last one stopped.
- **8 Dec, hierarchy and dashboard (mentor feedback):** a manager (Mira), supervisors who lead teams (Sam: Asha, Ravi; Gita: Neha, Vikram) and agents (DEC-039). Alerts go to the right supervisor, or the manager (DEC-040). Anything left 15 minutes is escalated to the manager and marked **Escalated** in the Queue (DEC-041). A new **Dashboard** replaces Today and Who has what (DEC-042). Supervisor picker on each agent's page, Team column on Agents. Demo company: 3 clients, 4 agents, both methods (Acme round-robin; Globex and Initech least loaded). `DEMO.md` is seven scenes. Flyway `V6`. 119 tests.

- **7 Dec, simpler roles, real tickets:** removed the supervisor role (DEC-037): ops run the Queue and hand-overs. New **Who has what** page: each agent's open tickets and how many come from each client. Tickets now carry a subject and customer (DEC-038), and Try it sends realistic ones (`ACME-1001`, "Parcel arrived damaged", Priya Sharma). The demo setup creates logins for all four agents. Flyway `V5`, checked on a database with supervisor data. 111 tests.

- **7 Dec, new look:** the web UI was redesigned: a sidebar, quiet panels, and a badge for each person whose ring shows if they're in (green), on leave (amber) or the last one in (red). Pico CSS was replaced by one small stylesheet. The Queue's team list uses a small "Re-assign" disclosure instead of a dropdown on every row. `DEMO.md` is now six short scenes.

- **7 Dec, browser demo:** `DEMO.md` is now a click-by-click demo as ops and agents, with no terminal on screen. `scripts/demo.py --setup-only` prepares the data and logins beforehand. Marking leave for today now says where the agent's not-started tickets went (to someone else, or to the Queue). 109 tests; the whole browser flow was clicked through.

- **7 Dec, cleanup:** docs cut from 6 to 4 and rewritten plainly (README, PRODUCT, DEMO, PROJECT_DOC). Every edge case listed with its test; new tests for the gaps (two tickets at once, deactivated agent, client with no agents, deactivated login, unknown client). A new demo script (`scripts/demo.py`, nothing to install) covers D1 to D13 and replaces the Python prototype, which was removed along with the unused Python environments and build output.
- **7 Dec, round 3:** supervisors. The Queue and `202`, in-app notifications, hand-overs, direct re-assign, tickets moving on leave (at once and hourly), the last-one-in warning. Flyway `V4`. Demo names changed because leave now moves tickets. 105 tests.
- **7 Dec, round 2:** the agent portal and ticket status. Flyway `V3` (with a backfill from existing assignments). 86 tests.
- **7 Dec, round 1:** sign-in, ops and admin screens, the API key on every JSON call. 66 tests.
- **7 Dec, Java port:** the Python prototype ported to Spring Boot with the same API and behaviour. Verified on Ziko's Mac (50 tests).
- **7 Dec, start:** problem breakdown, product brief, design, Python prototype (D1 to D7 passing).
