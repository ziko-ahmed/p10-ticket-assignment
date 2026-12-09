# Ticket Assignment Service

**Who gets this ticket?** The main app asks, and this service answers. It skips anyone on leave, shares the work fairly, and writes down why it picked each person. When nobody can take a ticket, it waits in a Queue and a supervisor picks someone by hand. If nobody acts within 15 minutes, the manager hears.

The team runs it from a web page: a dashboard of the whole day, agents, clients, leave and the sharing method. No code changes, no deploys.

**People and teams:** managers, supervisors and agents, in teams by what they're good at: Claims, Refunds, Tax, Bug fixes. A team's agents are **specialists** in its ticket types and get those tickets first; anyone else who helps out with a type gets it only when no specialist is free. A team has leads (supervisors), who hear about its tickets first, and managers, who get the escalations. Anyone can be in several teams.

```mermaid
flowchart LR
    main["Main app<br/>(creates tickets)"] -- "JSON API + API key<br/>POST /assign, /tickets" --> svc
    staff["Manager and Supervisors"] -- "web: Dashboard, Queue,<br/>Clients, Agents, Assignments" --> svc
    agent["Agent"] -- "web: My tickets, My leave" --> svc
    svc["Ticket Assignment Service<br/>(Spring Boot)"] --> db[("Postgres")]
```

| Doc | Read it for |
|---|---|
| [`docs/PRODUCT.md`](docs/PRODUCT.md) | How it works, every rule, every edge case, and a diagram of a ticket's whole life |
| [`docs/DEMO.md`](docs/DEMO.md) | How to show it: the brief's 7-step demo check, then the extras |
| [`docs/NOTE.md`](docs/NOTE.md) | The one-page note: how the second method works, why, what we assumed, what's next |
| [`docs/ER_AND_FLOW.html`](docs/ER_AND_FLOW.html) | The backend in six plain steps, and the ER diagrams. Open it in a browser |
| [`docs/ER.md`](docs/ER.md) | The ER diagrams (GitHub shows them); [`docs/ER-diagrams.pdf`](docs/ER-diagrams.pdf) is the same with notes, to print or send |
| [`docs/CODE_FLOW.html`](docs/CODE_FLOW.html) | How the code works, as diagrams: the layers, `POST /assign` step by step, moves, timers, statuses. Open it in a browser |
| [`docs/PROJECT_DOC.md`](docs/PROJECT_DOC.md) | Status, decisions, open questions, how the code is laid out |

## Run it on a Mac

You need **Java 25** and **Docker Desktop** (running).

```bash
brew install --cask temurin@25
echo 'export JAVA_HOME=$(/usr/libexec/java_home -v 25)' >> ~/.zshrc
source ~/.zshrc
```

Then, in this folder:

```bash
cp .env.example .env
./mvnw spring-boot:run
```

Open http://localhost:8080 and sign in with `ADMIN_EMAIL` and `ADMIN_PASSWORD` from `.env`. The database starts by itself in Docker.

To start again with an empty database: stop the app, run `docker compose down`, start it again.

## Who sees what

| Who | Lands on | Pages |
|---|---|---|
| **Manager** | Dashboard | Everything supervisors have, plus **Rules** (ticket types and weights) and **Users** (logins and roles). Gets escalations |
| **Supervisor** | Dashboard | **Board** (every ticket and who has it, in the same four columns plus the Queue; filter by team, agent or client; starts on the teams they lead), **Dashboard** (the day's numbers, every client, load per agent, tickets per agent per day, leave this week, each team's open tickets with Re-assign), **Queue** (tickets nobody could take, hand-over requests), **Clients**, **Agents** (leave, team, ticket types), **Teams** (who is in each team, who leads and manages it, and which ticket types and clients it covers), **Assignments** (the log), **Try it** (send test tickets; a stand-in for the main app) |
| **Agent** | My tickets | **My tickets**: a board with four columns (Not started, In progress, Waiting on customer, Resolved today). Drag cards to move them; open one for its description, priority, a checklist of sub-tasks, notes with their supervisor, and hand-over. **My leave** |

The manager adds every other login in **Users**. For an agent login, pick the agent it belongs to. Build teams on **Teams**, or tick an agent's teams on their page. Being in a team sets what an agent specialises in; their page, under **Ticket types**, sets what else they help out with.

**Adding, changing and removing.** Supervisors add and rename clients and agents, move agents between clients and teams, and change leave. Only the manager removes things. Anything with history (tickets or log rows) is **deactivated**, not deleted, and can be brought back; only unused things can be deleted for good. Removing an agent from a client, or deactivating them, moves their not-started tickets to someone else (or the Queue). An agent with started tickets can't be deactivated, and a client with open tickets can't either: move those first.

**Tickets come from the main app.** Nobody creates real tickets here. Try it and the demo scripts only stand in for the main app.

## The API (for the main app)

Every call needs the header `X-API-Key: <MAIN_APP_API_KEY>`. JSON uses `snake_case` and lowercase values (`round_robin`, `in_progress`).

| Call | What it does |
|---|---|
| `POST /assign {client_id, ticket_id, ticket_type?, subject?, customer?, description?, priority?}` | **200** with the agent and the reason. **202** `in_queue` when nobody is in (the ticket waits in the Queue for a supervisor). Sending the same ticket again is safe |
| `GET /tickets/{id}` · `PATCH /tickets/{id} {status?, priority?}` | Read a ticket (owner, status, subject, customer, description, priority), report progress (`in_progress`, `waiting_on_customer`, `resolved`, `closed`), or change the priority (`low`, `normal`, `high`, `urgent`). A step that isn't allowed gives 422. Priority only orders the agent's board: it never changes who gets a ticket |
| `/clients`, `/agents`, `/agents/{id}/leaves`, `/leaves/{id}`, `/ticket-types` | Set-up, the same things supervisors do on the web pages. Leave takes `start_date`, `end_date?` and `part?` (`full`, `morning` or `afternoon`) |
| `PATCH /clients/{id} {name?, strategy?, active?}` · `DELETE /clients/{id}`, `/agents/{id}`, `/ticket-types/{code}` | Change or remove. Deleting something with history gives 422: deactivate it instead |
| `/teams` (`GET`, `POST`, `PATCH /teams/{id}`, `DELETE /teams/{id}`) | Teams: `{name, agent_ids, lead_ids, manager_ids, ticket_types, client_ids}`. Empty `ticket_types` or `client_ids` means all. Agents show `specialties` (from their teams) next to `ticket_types` |
| `GET /health` | `{"status":"up"}`, or 503 when the database can't be reached. No key needed, for uptime checks |
| `GET /assignments?client_id=&agent_id=&date=` | The log |

Errors always look like `{"error": "NOT_FOUND", "message": "...", "details": {...}}`.

```bash
curl -s -X POST localhost:8080/assign -H "X-API-Key: change-me" -H "Content-Type: application/json" -d '{"client_id":"acme","ticket_id":"ACME-1","subject":"Parcel arrived damaged","customer":"Priya Sharma"}'
```

## Demo scripts

| Script | What it does |
|---|---|
| `python3 scripts/demo.py --setup-only` | Creates the demo company, the teams and every login. See `docs/DEMO.md` |
| `python3 scripts/upgrade_teams.py` | For a database made by the demo before 9 Dec: switches it to the new teams, agents and ticket types, keeping every ticket. Run once after restarting |
| `python3 scripts/demo.py` | Plays the whole demo by itself, slowly, with a caption per step: the brief's 7 steps (including a real restart), then the extras. `--pace 6` slower, `--step` waits for Enter |
| `python3 scripts/live.py` | Plays the main app during a demo: a ticket to a random client every 4 seconds (`--every 2`, `--count 20`). Ctrl+C stops it |

## Settings (`.env`)

| Setting | What it's for |
|---|---|
| `MAIN_APP_API_KEY` | The key the main app sends. While it's empty, the API answers 503 |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | The first login. Created on start, only while there are no logins at all |
| `TIMEZONE` | What "today" means for leave and counts. Default `Asia/Kolkata` |
| `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` | Only when deployed (Neon). Locally, Docker handles it |
| `MOVE_TICKETS_CRON` | How often not-started tickets move off people on leave. Default hourly |
| `ESCALATE_AFTER_MINUTES` | How long a waiting ticket or hand-over request may sit before the manager hears. Default 15 |
| `ESCALATION_CRON` | How often that is checked. Default every minute |
| `REMEMBER_ME_KEY` | Signs the cookie that keeps people signed in for a week, also across restarts. Unset: made from the other secrets |
| `MIDDAY` | Where a half day splits: a morning off ends here, an afternoon off starts here. Default `13:00` |
| `OWNER_CHANGE_WEBHOOK_URL` | Optional. When a ticket changes hands after it was assigned (leave, hand-over, re-assign, Queue), the service POSTs `{ticket_id, client_id, agent_id, status, reason, changed_at}` here. Three tries, then it's logged. Empty: off |
| `OWNER_CHANGE_WEBHOOK_SECRET` | Optional. Sent as `X-Webhook-Secret` so the main app can check the call is ours |
| `CLOCK_OVERRIDE` | Demo only: pretend it's another moment, e.g. `2026-12-08T10:00:00+05:30` |

## Tests

```bash
./mvnw verify
```

180 tests on a real Postgres in Docker: the rules, every edge case in `docs/PRODUCT.md`, every page with real sign-in, the API, the D1–D7 demo with a restart, and the code layout rules. No Docker? Point them at any Postgres with `TEST_DATABASE_URL`, `TEST_DATABASE_USERNAME` and `TEST_DATABASE_PASSWORD`.

## When something goes wrong

| You see | Do this |
|---|---|
| `release version 25 not supported` | Maven is on an older Java. Install Java 25 and set `JAVA_HOME` (above) |
| `Port 8080 was already in use` | An old copy is still running: `kill $(lsof -ti tcp:8080)` |
| A Docker or Compose error on start | Start Docker Desktop |
| Every page sends you to sign in, and the log says "Nobody can sign in yet" | Set `ADMIN_EMAIL` and `ADMIN_PASSWORD` in `.env`, restart |
| The API answers 401 | Send `X-API-Key` with the value from `.env` |
| "No access" on a page | That role can't open it (see "Who sees what") |
| Flyway says a checksum doesn't match | A migration that already ran was edited. Locally: `docker compose down` |
| zsh says `command not found: #` | Paste commands without `#` comments |
