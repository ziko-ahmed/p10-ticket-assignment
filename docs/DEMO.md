# Demo: the brief's demo check, then the extras (about 10 minutes)

**Part 1** follows the brief's demo check, step by step, in its order. **Part 2** carries on from there and shows what we added: the hierarchy, the dashboard, the agent's view and escalation.

**The company.** 3 clients, 10 agents, 4 ticket types, and both methods:

| Client | Agents | Method at the start |
|---|---|---|
| Acme | Asha, Ravi, Neha, Kavya, Pooja, Dhruv, Tanvi | Round-robin |
| Globex | Vikram, Asha | Least loaded today |
| Initech | Ravi, Vikram, Farhan, Ishaan | Least loaded today |

**The teams**, by what they're good at. A team's agents are specialists in its ticket type and get those tickets first.

| Team | Handles | Lead | Manager | Agents |
|---|---|---|---|---|
| Claims | Claims (weight 1) | Sam | Mira | Asha, Ravi, Neha, Vikram |
| Refunds | Refunds (weight 2) | Gita | Dev | Ravi, Kavya |
| Tax | Tax queries (weight 2) | Kiran | Dev | Pooja, Farhan |
| Bug fixes | Bug reports (weight 3) | Kiran | Dev | Dhruv, Tanvi, Ishaan |

Ravi is in two teams. Asha also helps out with refunds as a generalist, when nobody from Refunds is free. Steps 1 to 7 use claims, so only the Claims people get those tickets; the others show in the reason as "doesn't handle claim".

Every login uses the password `demo-pass-1`: managers `mira@`, `dev@`; supervisors `sam@`, `gita@`, `kiran@`; agents `neha@`, `asha@`, `ravi@` and the rest, all `@example.com`.

## Before you show it (2 minutes, off-screen)

1. Stop the app if it's running (Ctrl+C).
2. In the project folder: `docker compose down`, then `ESCALATE_AFTER_MINUTES=2 ./mvnw spring-boot:run`.
   Normally the manager hears after 15 minutes. With 2, you can show it in Part 2.
3. When it says `Started`, in another terminal: `python3 scripts/demo.py --setup-only`
4. Sign in as **Sam** in a normal window and **Neha** in a private window.

## Hands-free: let it run by itself

Instead of clicking, you can let the script play the whole demo below (Parts 1 and 2) slowly, while you talk:

1. Do steps 1–4 of "Before you show it". Open Sam's **Dashboard**, and Neha's **My tickets** in the private window. The pages update by themselves every few seconds.
2. In a terminal next to the browser: `python3 scripts/demo.py`
3. Each step prints a caption: what the brief asks, and where to look. Read it out while it happens.

- **Restart:** step 7 stops and restarts the service by itself, and everyone stays signed in. Startup takes about 20 seconds.
- **Speed:** `--pace 6` is slower. `--step` waits for Enter before each step, so you can talk as long as you like.
- **Stopping it:** Ctrl+C stops the script. The service keeps running afterwards; stop it with `kill $(lsof -ti tcp:8080)`.

To click through it yourself instead, follow the steps below.

**Try it** (in Sam's menu) plays the main app: pick a client and how many tickets, then **Send tickets**. Each result shows who got the ticket and why.

## Part 1: the demo check

### 1. Send 6 Acme tickets
**Try it →** Acme, 6. They go **Asha, Ravi, Neha, Asha, Ravi, Neha**, each with a reason like `round_robin: next in the rotation after Asha`.

### 2. Neha on leave today
**Dashboard →** Neha's **Off today**. Her 2 not-started tickets move to someone else straight away.
**Try it →** Acme, 4: **Asha, Ravi, Asha, Ravi**. Each reason says `skipped Neha (on leave …)` with today's date.

### 3. Neha's leave ends
**Dashboard →** Neha's **End leave**. **Try it →** Acme, 3: **Neha, Asha, Ravi**. She's back in the rotation.

### 4. Asha on leave
**Dashboard →** Asha's **Off today**. Her 6 not-started tickets move to someone else.
**Try it →** Globex, 3: all **Vikram**. **Try it →** Acme, 2: **Neha, Ravi**.

### 5. Switch Acme to the second method
**Try it →** Initech, type **Refund**, 2: both go to **Ravi** (he's in Refunds, the others at Initech don't do refunds, and a refund counts as 2).
**Clients → Acme →** Method: **Least loaded today → Save**. **Try it →** Acme, 3: all three go to **Neha**.
**Why:** the reason shows the counts, `least work today across all clients (Neha 10 [5 added for starting late], Ravi 14)`. Least loaded counts work across all clients, so Ravi's Initech refunds make him the busier one. Round-robin would have gone Neha, Ravi, Neha: it only looks at Acme's own turn order. Neha being off this morning doesn't flood her either: she's counted level with the least busy colleague when she came back. And it counts tickets received today, not still open, so a fast agent like Ravi isn't given more for clearing his queue. The full reasoning is in `NOTE.md`.
**Tip:** before sending, **Clients → Acme → Who gets the next ticket?** shows the pick and its reason without assigning anything.

### 6. Every Globex agent on leave
Asha is already off. **Agents → Vikram:** a red note warns he's the last one in for Globex. **Add leave** anyway: his 3 Globex tickets go to the Queue.
**Try it →** Globex, 1: **Nobody**, with the message *No agent is available for Globex right now. The ticket waits in the Queue*. The main app gets a clear `202 in_queue`, not an error, and nobody is picked anyway.

### 7. Restart the service
**Clients → Acme →** back to **Round-robin**. **Try it →** Acme, 1: it goes to **Ravi** (after Neha, skipping Asha).
In the terminal: **Ctrl+C**, then `ESCALATE_AFTER_MINUTES=2 ./mvnw spring-boot:run` again. Sign in again when it's up.
**Try it →** Acme, 1: it goes to **Neha**, the next one after Ravi, not back to the start of the list. Everything else is still there too: tickets, leave, the log.

> All 7 steps are also automatic tests: `./mvnw verify` runs them (`DemoFlowTest`), with a real restart.

## Part 2: the extras

### 8. The agent's board
**Neha → My tickets.** A board of only her own tickets, urgent ones on top.
- **Move one:** drag a card from **Not started** to **In progress**. Only the columns it may go to light up.
- **Open it:** click the card. Add three sub-tasks ("Call the courier"…), tick one off, and add a note.
- **Back on the board:** the card now shows 1/3 and 1 note.
- **Half day:** **My leave →** tomorrow, **Afternoon** → **Add leave**.

### 9. The supervisor steps in
**Sam → Queue.** A red count, notifications, and the Globex tickets waiting. Sam hears because he leads Claims. Gita (Refunds) and Kiran (Tax, Bug fixes) don't. On one ticket: **Give it to… → Ravi (outside Globex) → Assign**.

### 10. A hand-over goes to the lead of the agent's team
**Neha →** her started ticket's page → **Ask to hand it over** → "Going home sick".
**Sam's window → Queue.** The request is there, because Neha is in Claims, which he leads. Gita's and Kiran's Queues don't have it. **Approve**.

### 11. The dashboard, and the manager
**Gita → Dashboard.** Click any ticket in **Teams** to open it: she sees Neha's checklist and can reply to her note. Then the rest of the dashboard:
- the numbers;
- every client and who's in;
- **Load today** per agent;
- **Tickets per day** for the last 7 days;
- **Leave this week**;
- **Teams**, with each agent's open tickets and **Re-assign**.

**Sam's window → Board.** Every ticket and who has it: the Queue first, then the agents' columns. It starts on the teams Sam leads; switch **Team** to Everyone, or pick an agent or a client. Asha shows an amber ring (on leave) on her started tickets.

The Globex tickets have now waited over 2 minutes, so they show **Escalated**. Sign out, sign in as **Mira**: her **Queue** has the "Escalated: …" messages, and her menu adds **Rules** and **Users**.

### 12. Teams by what they're good at
**Dashboard →** Asha's **End leave**. **Try it →** Acme, type **Refund**, 2: they go to **Kavya** and **Ravi**, the Refunds team, with `specialist in refund` and `skipped … Asha (not a refund specialist)`. Asha helps out with refunds, but only when nobody from Refunds is free.
**Try it →** Acme, **Tax query**, 1 → Pooja (Tax). **Bug report**, 1 → Dhruv (Bug fixes).
**Teams:** four teams, one per kind of work. Ravi is in two, Kiran leads two, Dev manages three. A refund waiting in the Queue goes to Gita and escalates to Dev; a claim goes to Sam and Mira.

## If she asks

- **Sending the same ticket twice?** Same answer, never assigned twice.
- **Specialists?** Being in a team makes you a specialist in what it handles. **Try it →** Acme, *Refund*: Kavya or Ravi gets it; Asha is skipped as "not a refund specialist". Put both on leave and Asha gets it. **Clients → Acme → Who gets the next ticket?** shows this without sending anything.
- **Half-day leave?** Morning means off before 1 pm, afternoon means off from 1 pm. On that day, the person gets tickets only in the half they're in.
- **An agent in no team?** Their alerts go to the managers. The dashboard lists them under **No team yet**.
- **Someone off sick with a ticket half done?** **Dashboard → Teams → Re-assign**. The log notes there was no request.
- **Keep tickets coming while you talk?** In a spare terminal: `python3 scripts/live.py`. The counts above will then be higher.
- **What's next?** See `NOTE.md`: capacity weights, Slack alerts, change history.

## If something looks off

| You see | Do this |
|---|---|
| Setup says `The database isn't empty` | Stop the app first, then `docker compose down`, start it, run the setup again |
| Names or counts differ from above | Start again from "Before you show it" (and don't run `live.py` until Part 2) |
| Nothing escalated in step 11 | The app was started without `ESCALATE_AFTER_MINUTES=2`, so it waits 15 minutes |
| "No access" | That window is signed in as someone else |
