# Product

What the service does, who uses it, and exactly what happens in every case.

## 1. The problem

Today the main app hands out tickets round-robin over a list of agents written into its code.
- **Tickets go to people on leave.** Neha is off sick, still gets tickets, and someone moves them by hand hours later. Clients wait.
- **The load isn't fair.** Asha works for two clients, and each client's rotation ignores the other, so she carries the most.
- **Every change needs an engineer.** Adding or moving an agent is a code change and a deploy.

**The fix:** a separate service that answers one question, *"who gets this ticket?"*, using data the team controls themselves.

## 2. Who uses it

| Who | What they need | What they use |
|---|---|---|
| **Main app** | One reliable call, clear answers | The JSON API with an API key |
| **Supervisor** | Lead a team of agents: keep every client covered, react fast when someone is out, and step in when the rules can't decide (nobody free, or a started ticket must move) | Web pages: Dashboard, Queue, Clients, Agents, Assignments |
| **Manager** | See everything, hear when supervisors don't act, set the rules, manage logins | Everything supervisors have, plus Rules and Users |
| **Agent** | A fair share, no tickets while away, a simple way to say "I'm off" | My tickets, My leave. They still *work* tickets in the main app |

**Teams**

```
Claims     handles claims        lead: Sam     manager: Mira   agents: Asha, Ravi, Neha, Vikram
Refunds    handles refunds       lead: Gita    manager: Dev    agents: Ravi, Kavya
Tax        handles tax queries   lead: Kiran   manager: Dev    agents: Pooja, Farhan
Bug fixes  handles bug reports   lead: Kiran   manager: Dev    agents: Dhruv, Tanvi, Ishaan
```

- A team is a group that is **good at one kind of work**: claims, refunds, tax, bug fixes. It has a name, any number of **agents**, **leads** (supervisors) and **managers**. Anyone can be in several teams: Ravi is in Claims and Refunds, Kiran leads two teams.
- A team **handles** some ticket types. Its agents are **specialists** in them, so they get those tickets first at the clients they work for. A team can also be limited to some clients, for its alerts.
- Teams decide **who is first in line** for their ticket types, **who hears about what**, and **what people see**. Who can get a client's tickets at all is still the client's agents (§3). Any supervisor can still act on any ticket.
- **Who hears what:**
  - a ticket waits in the Queue → the leads of every team that has one of that client's agents and covers the ticket's type and client;
  - an agent asks to hand a ticket over → the leads of their teams that cover that ticket (or of any of their teams if none does);
  - no active lead to tell → the managers;
  - nobody acts within **15 minutes** → the managers of those teams, or every manager if they have none (**escalation**, once per wait).
- An agent in no team is listed under **No team yet**, and alerts about them go to the managers.

**The dashboard** is the home page for the manager and supervisors. On one page:
- the day's numbers: tickets today, waiting in the Queue, escalated, hand-over requests, agents in;
- every client: covered or not, who's in, who's the last one in, with **Off today** and **End leave**;
- **Load today**: a bar per agent, tickets from all clients;
- **Tickets per day**: how many tickets each agent was given on each of the last 7 days (click a number for those tickets);
- **Leave this week**: who is off on which of the next 7 days, including half days;
- **Teams**: each team's agents with their open tickets (subject, customer, client) and **Re-assign**. An agent in two teams shows in both.

## 3. How a ticket is assigned

1. **Who can take it?** The client's agents who are active and **not on leave right now**. Leave is per person and covers all their clients. It can be a whole day, a range of days, or a **half day**: a morning off means away before 1 pm, an afternoon off means away from 1 pm.
2. **Who handles this type?** For each ticket type an agent is a **specialist** (they're in a team that handles it), **helps out** with it (a generalist, set on their page), or **doesn't handle** it. Specialists who are free come first. If none is free, the free generalists. If nobody free handles it at all, anyone free gets it, and the reason says so. The reason names the step: `least_loaded: specialist in refund; …; skipped Asha (not a refund specialist)`.
3. **The client's method picks one:**
   - **Round-robin:** the next person in the client's order, after whoever got the last ticket. It survives restarts.
   - **Least-loaded:** whoever has the least work today **across all their clients** (a refund can count as 2 claims). A tie goes to whoever has waited longest. This is fairer for people like Asha who work for two clients, and speed doesn't change anyone's share.
4. **Every pick is logged with a plain reason**, e.g. `round_robin: next in the rotation after Ravi; skipped Neha (on leave 07 Dec)`.
5. **Nobody free?** The ticket isn't dropped. It waits in the **Queue**, the main app gets `202 in_queue`, and the supervisors of that client's agents get an in-app notification. A supervisor gives it to anyone who is in today, even someone from another client, and the log says so. Left for 15 minutes, it goes to the manager.

## 4. After a ticket is assigned

A ticket carries what it's about: a **subject**, a **customer** and a **description** (all optional, sent by the main app), and a **priority**: low, normal (the default), high or urgent. Everyone sees them next to the ticket ID, e.g. *ACME-1003: Screen cracked on arrival, Karan Mehta*.

**Agents work their tickets here, on a board.** My tickets has four columns: Not started, In progress, Waiting on customer, Resolved today. Urgent tickets sit at the top of each column.
- **Moving a card:** drag it to another column. A card only drops where its ticket may go: Not started can't jump straight to Resolved. On a phone, the **Move** menu does the same.
- **The ticket's page:** clicking a card opens it, with the description, why they got it, priority, hand-over, sub-tasks and notes.
- **Sub-tasks:** a checklist the agent writes and ticks off. The card shows progress (2/4). Only the ticket's agent changes it, and it freezes once the ticket is finished.
- **Notes:** the agent and their supervisor write to each other on the ticket.
- **Priority:** the main app sets it and can change it later. The agent and supervisors can change it on the ticket's page. It only sorts the board: **it never changes who gets a ticket**.
- **When a ticket moves:** its sub-tasks and notes go with it, so the new owner sees what was done.

Supervisors and the manager open any ticket from the dashboard at `/ops/tickets/{id}`. They can read the checklist, add notes and change the priority.

**Two boards, on purpose.** An agent's board has only their own tickets: it keeps them focused, keeps customer details with the people handling them, and nobody picks tickets off a shared board (the assignment methods decide that). The **supervisors' board** (`/ops/board`) has every ticket:
- **Lanes:** the Queue first, then the same four columns.
- **Cards:** each shows who has it, their team, and an amber ring when they're on leave.
- **Filters:** by team, agent and client. A supervisor starts on their own team; the manager starts on everyone.
- **No dragging:** supervisors don't drag cards, because status is the agent's to set. They open a card to read it, add a note, change the priority or re-assign it.


| Status | Meaning | Who sets it |
|---|---|---|
| **Not started** | Given to the agent | The service |
| **In progress** / **Waiting on customer** | The agent is working on it ("started") | Agent, or the main app |
| **Resolved** → **Closed** | Done (a resolved ticket can be reopened) | Agent, or the main app |
| **In the Queue** | Nobody could take it, so it waits for a supervisor | The service |

**When the owner goes on leave:**
- **Not started:** it moves by itself with the client's method, or to the Queue if nobody is free. This happens at once for leave that starts today, and on the morning it starts for leave booked ahead. For an afternoon off, it happens at 1 pm.
- **Started:** it stays. The agent finishes it, or **asks their supervisor to hand it over**. A supervisor approves (picks someone, or lets the method pick) or declines with a note the agent sees.
- **Suddenly sick and can't ask:** a supervisor re-assigns it directly from the **Dashboard**. The log says "no request".
- **Agents never re-assign.** Only a supervisor or the manager moves a started ticket.

## 5. A ticket's whole life

```mermaid
flowchart TD
    new(["Main app sends a ticket<br/>POST /assign"]) --> known{"Known client<br/>and ticket type?"}
    known -- "no" --> err["404 or 422<br/>nothing assigned"]
    known -- "yes" --> again{"Already<br/>assigned?"}
    again -- "yes" --> same["Same answer again<br/>(safe to retry)"]
    again -- "no" --> who["Who can take it today?<br/>the client's active agents,<br/>minus anyone on leave"]
    who --> anyone{"Anyone?"}
    anyone -- "no" --> queue["Waits in the Queue · 202<br/>supervisors told"]
    anyone -- "yes" --> type{"Anyone who handles<br/>this ticket type?"}
    type -- "yes" --> pick
    type -- "no" --> fallback["Use anyone available<br/>(the reason says so)"]
    fallback --> pick["The client's method picks one<br/>round-robin or least-loaded"]
    pick --> assigned["Assigned · Not started<br/>logged with the reason"]
    queue -- "a supervisor picks anyone in today<br/>(even from another client)" --> assigned
    queue -. "nobody acts in 15 min" .-> mgr["Manager told"]
    assigned -- "agent starts" --> working["In progress ⇄ Waiting on customer"]
    working -- "agent resolves" --> done["Resolved → Closed<br/>(can be reopened)"]
    assigned -- "owner goes on leave:<br/>moves by itself" --> who
    working -- "owner can't finish:<br/>asks for a hand-over" --> sup{"Their supervisor"}
    sup -. "nobody acts in 15 min" .-> mgr
    sup -- "declines (agent sees why)" --> working
    sup -- "approves: picks someone,<br/>or lets the method pick" --> who
    working -- "owner suddenly off sick:<br/>a supervisor re-assigns directly" --> who
```

## 6. Every edge case

Each one has an automated test (in `src/test/java/io/prosperr/assignment/`). The **Demo** column points to the step in `docs/DEMO.md` that shows it.

**Assigning**

| Case | What happens | Test | Demo |
|---|---|---|---|
| The same ticket is sent twice (the main app retries) | Same agent again, nothing assigned twice | `AssignmentServiceTest.sameTicketTwice…` | |
| The same ticket ID for a different client | Refused (409) | `AssignmentServiceTest.ticketIdReused…` | |
| Unknown client | 404 | `HttpContractTest.errorsShareOneShape` | |
| Unknown ticket type | 422, listing the known types | `HttpContractTest.errorsShareOneShape` | |
| Two tickets at the same moment | Never both go to the same "next" agent (the client is locked while picking) | `AssignmentServiceTest.twoTicketsAtTheSameMoment…` | |
| Someone on leave | Skipped, and the reason says so | `AvailabilityTest`, `DemoFlowTest` | Step 2 |
| Someone works for two clients (Asha) | Her leave covers both. Least-loaded counts her work from both | `DemoFlowTest`, `LeastLoadedTest` | Step 2 |
| Deactivated agent | Gets nothing from any client until reactivated | `AssignmentServiceTest.deactivatedAgents…` | |
| Agent removed from a client | Stops getting that client's tickets. Their not-started tickets for it move to someone else, or the Queue; started ones stay | `HttpContractTest.removedMember…`, `RecordChangesTest.removingAnAgentFromAClient…` | |
| A specialist is free | Only specialists in that type are considered; generalists are skipped with "not a refund specialist" | `AvailabilityTest.specialistsComeFirst…`, `TeamsAndSkillsTest.refundsGoToTheSpecialistFirst…` | Extra 6 |
| No specialist free | Generalists get it, then anyone free (flagged) | `TeamsAndSkillsTest.refundsGoToTheSpecialistFirst…` | |
| Someone starts late (back from leave, morning off, added today) | Least loaded counts them level with the least busy colleague already in, not at zero, so they aren't flooded. The reason shows `[n added for starting late]` | `LeastLoadedTest.someoneWhoStartedLate…`, `RecordChangesTest.backFromAMorningOff…` | Step 5 |
| Nobody free handles this ticket type | Anyone free gets it, flagged in the reason | `AssignmentServiceTest.fallsBackToAnyone…` | |
| Only one person handles the type | They get it | `AssignmentServiceTest.ticketTypeGoesTo…` | — |
| Method switched, and switched back | Round-robin carries on after whoever got the last ticket | `DemoFlowTest` | — |
| The service restarts | Nothing is lost. Round-robin carries on where it stopped | `DemoFlowTest` | — |
| A ticket just after midnight | Counts for the new day in IST, not UTC | `HttpContractTest.daysFollowLocalTime…` | |

**Nobody available**

| Case | What happens | Test | Demo |
|---|---|---|---|
| Everyone is on leave | Ticket waits in the Queue, main app gets 202, supervisors told | `QueueServiceTest.d12…`, `HttpContractTest.nobodyAvailable…` | Step 6 |
| The client has no agents at all | Same: it waits in the Queue | `QueueServiceTest.aClientWithNoAgents…` | |
| The main app retries a waiting ticket | Still waits (no second notification). Once someone is back, a retry assigns them | `QueueServiceTest.theMainAppRetrying…` | |
| Leave would leave a client with nobody | Warned first (agent page, "Last one in" on the Dashboard), never blocked: a sick person must be able to go | `WebPagesTest.opsSeeWhoIsTheLastOneIn` | Step 6 |
| A supervisor gives it to someone from another client | Allowed, and the reason says "doesn't work for Globex" | `QueueServiceTest.d12…` | Step 9 |
| Two supervisors pick for the same ticket | The first wins. The second is told who has it | `QueueServiceTest.d12…` | |
| Picking someone who's on leave or deactivated | Refused with a clear message | `QueueServiceTest.byHandOnly…` | |

**Leave and moving tickets**

| Case | What happens | Test | Demo |
|---|---|---|---|
| Leave for one day, or a range | Both work | `LeaveServiceTest` | Step 2 |
| A morning off | Skipped before 1 pm, gets tickets again from 1 pm | `HalfDayLeaveTest.aMorningOff…`, `DayPartTest` | Step 8 |
| An afternoon off | Gets tickets in the morning. At 1 pm her not-started tickets move and she's skipped | `HalfDayLeaveTest.anAfternoonOff…` | |
| A half day over more than one date | Refused: a half day is a single date | `HalfDayLeaveTest.aHalfDayIsOneDate`, `HttpContractTest.halfDayLeave…` | |
| Morning and afternoon off the same day | The second is refused as overlapping. Mark the whole day instead | `HalfDayLeaveTest.aHalfDayStillBlocks…` | |
| Leave entirely in the past, end before start, overlapping leave | Refused | `LeaveServiceTest`, `DateRangeTest` | |
| Ending leave that hasn't started | Cancelled | `LeaveServiceTest` | |
| Ending leave that's already going | Cut to end yesterday, so past days stay true | `LeaveServiceTest` | — |
| Leave starts today, agent holds tickets | Not-started ones move at once. Started ones stay | `QueueServiceTest.d13…` | Steps 2, 10 |
| Leave booked for a later day | Tickets move on that morning (hourly check) | `QueueServiceTest.leaveMarkedInAdvance…` | |
| Nobody else is in when tickets must move | They go to the Queue | `QueueServiceTest.aNotStartedTicketGoesToTheQueue…` | Step 6 |
| A moved ticket | Counts as work for its new owner. The old owner's log row says "Moved on" | `DemoFlowTest`, `WebPagesTest` | — |
| An agent marks their own leave | Takes effect at once, their supervisor sees it | `WebPagesTest.anAgentAddsAndEnds…` | Step 8 |
| An agent tries to end someone else's leave | Not found | `WebPagesTest.anAgentAddsAndEnds…` | |

**Ticket status and hand-overs**

| Case | What happens | Test | Demo |
|---|---|---|---|
| A step the lifecycle doesn't allow (e.g. Not started → Closed) | Refused (422) | `TicketStatusTest`, `HttpContractTest.badTicketStatus…` | — |
| An agent changes someone else's ticket | Not found | `TicketServiceTest.someoneElses…` | |
| The main app reports status | `PATCH /tickets/{id}` | `HttpContractTest.theMainApp…` | — |
| Hand-over for a not-started ticket | Not needed (it moves by itself on leave), so refused | `QueueServiceTest.handoverRules` | |
| Asking twice, or with no reason | Refused | `QueueServiceTest.handoverRules` | |
| A supervisor declines | Ticket stays. The agent sees the answer | `QueueServiceTest.handoverRules` | |
| The ticket is resolved while a request is waiting | The request closes itself | `QueueServiceTest.handoverRules` | |
| Approved, but nobody else is in | The ticket goes to the Queue | `QueueServiceTest.approvingWhenNobody…` | |
| Agent suddenly sick, can't ask | A supervisor re-assigns directly, logged as "no request" | `QueueServiceTest.opsReassignDirectly…` | |

**Hierarchy, escalation and the dashboard**

| Case | What happens | Test | Demo |
|---|---|---|---|
| A ticket waits for a client whose agents are in two teams | Both supervisors are told, the manager isn't | `QueueServiceTest.aWaitingTicketTellsEverySupervisor…` | Step 9 |
| An agent asks for a hand-over | Only their own supervisor is told | `QueueServiceTest.d13…` | Step 10 |
| No active supervisor (none set, or deactivated) | The manager is told instead | `QueueServiceTest.withNoActiveSupervisor…`, `aClientWithNoAgents…` | |
| Making someone a supervisor who isn't one (the manager, an agent) | Refused: "Pick an active supervisor" | `QueueServiceTest.aSupervisorMustBe…`, `WebPagesTest.theManagerPuts…` | |
| A ticket waits in the Queue 15 minutes | Marked **Escalated**, the manager is told once (not every minute) | `EscalationServiceTest.aTicketLeftInTheQueue…` | Step 11 |
| A hand-over request nobody decides in 15 minutes | Same. A request that was decided isn't escalated | `EscalationServiceTest.anUndecidedHandover…` | |
| Nothing is waiting | Nothing escalated | `EscalationServiceTest.nothingWaiting…` | |
| The dashboard | Numbers, every client, load per agent, leave this week, each team's open tickets | `DashboardServiceTest.onePageShows…`, `WebPagesTest.theDashboardShows…` | Step 11 |
| Tickets per agent per day | The last 7 days. A moved ticket counts for its new owner, the same way least loaded counts it | `DashboardServiceTest.ticketsPerDay…`, `aMovedTicketCounts…` | Step 11 |
| An agent with no team | Listed under **No team yet** on the dashboard | `DashboardServiceTest.agentsWithNoSupervisor…` | |
| An agent opens the dashboard or the Queue | "No access" (403) | `WebPagesTest.agentsCannotOpenTheQueueOrTheDashboard` | |

**Working a ticket**

| Case | What happens | Test | Demo |
|---|---|---|---|
| The main app sends a description and priority | Shown on the card and the ticket's page. No priority means normal | `TicketWorkServiceTest.theMainAppSends…`, `HttpContractTest.ticketsCarryADescription…` | Extra 1 |
| Priority changes (main app, agent, supervisor) | The board re-sorts; the owner never changes | `TicketWorkServiceTest.priorityCanChange…` | |
| An unknown priority, or a PATCH with nothing in it | Refused (422) | `HttpContractTest.ticketsCarryADescription…` | |
| A card dragged where it can't go (Not started → Resolved) | That column doesn't light up and won't take it | browser check | Extra 1 |
| Sub-tasks | Only the ticket's agent adds, ticks or removes them; supervisors read them. Frozen once finished. Up to 30 | `TicketWorkServiceTest.theAgentKeeps…`, `onlyTheTicketsAgent…`, `aFinishedTickets…` | Extra 1 |
| Notes | The agent and any supervisor or manager. Another agent can't see the ticket at all | `TicketWorkServiceTest.theAgentAndSupervisors…`, `WebPagesTest.anAgentWorksATicket…` | Extra 3 |
| The supervisors' board | Every ticket in its column with its agent and team; the Queue first; filters by team, agent, client; only today's finished tickets | `TeamBoardServiceTest`, `WebPagesTest.supervisorsSeeEveryTicket…` | Extra 5 |
| A Queue ticket on a team's board | Shown when one of that team's agents works for its client; hidden when one agent is picked | `TeamBoardServiceTest.theQueueComesFirst…` | |
| An agent opens the supervisors' board | "No access" (403) | `WebPagesTest.supervisorsSeeEveryTicket…` | |
| A ticket changes owner | Its sub-tasks and notes go with it | `TicketWorkServiceTest.theChecklistAndNotesStay…` | |

**Sign-in and access**

| Case | What happens | Test | Demo |
|---|---|---|---|
| A page without signing in | Sent to sign in | `WebPagesTest.pagesNeedASignIn` | — |
| A JSON call without the key | 401. With no key configured at all: 503 | `HttpContractTest.everyJsonEndpoint…` | — |
| Wrong password, or a deactivated login | Can't sign in | `WebPagesTest.signIn…` | |
| A role opens a page it shouldn't | "No access" (403) | `WebPagesTest.agentsAndOps…`, `agentsCannotOpenTheQueueOrTheDashboard` | |
| A form posted from another site | Refused (CSRF token) | `WebPagesTest.formsNeedTheCsrfToken` | |
| The last active manager is demoted or deactivated | Refused: there's always a manager | `UserServiceTest.thereIsAlwaysAnActiveAdmin` | |
| Two logins for one agent, or an agent login changing role | Refused | `UserServiceTest.agentLogins…` | |

**Adding, changing and removing**

| Case | What happens | Test | Demo |
|---|---|---|---|
| Rename a client or agent | Supervisors can. IDs never change, so the log and the main app aren't affected | `RecordChangesTest.aClientCanBeRenamed…`, `WebPagesTest.teamsAndClientsAreChanged…` | |
| Remove a client, agent, login or ticket type | Manager only. Deleted for good only if it was never used; otherwise **deactivated** (and can be brought back) | `RecordChangesTest`, `WebPagesTest.onlyTheManagerRemoves…`, `HttpContractTest.clientsAgentsAndTicketTypes…` | |
| Deactivate a client with open tickets | Refused: finish or move them first. A deactivated client takes no new tickets | `RecordChangesTest.aClientWithOpenTickets…` | |
| Deactivate an agent with started tickets | Refused: re-assign them first. Not-started tickets move, like leave | `RecordChangesTest.anAgentWithStartedTickets…` | |
| Delete an agent | Only with no tickets, no log rows and no login | `RecordChangesTest.onlyAnAgentWithNoTickets…` | |
| A supervisor or manager is deleted, or their role changes | They stop leading or managing their teams. The teams and their agents stay | `RecordChangesTest.aSupervisorWhoLeaves…` | |
| Teams: add, rename, delete, change people and what they cover | Supervisors and the manager; deleting a team is manager-only and changes no tickets. Names are unique | `TeamsAndSkillsTest.peopleCanBeInSeveralTeams…`, `WebPagesTest.teamsAndClientsAreChanged…`, `HttpContractTest.teamsAndSpecialties…` | |
| A lead who isn't an active supervisor, or a manager who isn't a manager | Refused | `QueueServiceTest.aLeadMustBe…` | |
| Specialists come from teams | Joining a team that handles refunds makes you a refund specialist; leaving it undoes that | `TeamsAndSkillsTest.joiningATeamMakesYouASpecialist…` | Extra 6 |
| Other types per agent | Helps out or doesn't, per type, on the agent's page. Their teams' types always count. Handling none is refused; handling every type is stored as "every type", so new types are included | `TeamsAndSkillsTest.otherTypesAreSetPerAgent…` | |
| A waiting refund | Goes to the Refunds lead (Gita), escalates to its manager (Dev), not to the Claims team | `TeamsAndSkillsTest.aWaitingRefundTells…` | Extra 6 |
| A hand-over of a claim by someone in Claims and Refunds | Only the Claims team's leads hear | `TeamsAndSkillsTest.aHandOverGoesToTheLeads…` | |
| A login is deleted or deactivated while signed in | Signed out on their next click | `WebPagesTest.aDeletedLoginIsSignedOut` | |
| Change a login's email | Must stay unique. There's always an active manager | `RecordChangesTest.loginsKeepAManager…` | |
| Escalations | Go to the managers of the teams involved (set on **Teams**); every manager if none is set | `RecordChangesTest.escalationsGoToTheTeamsOwnManager` | |
| Delete a ticket type | Only if unused, not the default, and nobody handles it | `RecordChangesTest.onlyAnUnusedTicketType…` | |
| Change leave dates | Started leave keeps its first day; no past dates; no overlap | `RecordChangesTest.leaveDatesCanBeChanged` | |
| Who gets the next ticket? | The client page shows the pick and its reason. Nothing is assigned or logged | `RecordChangesTest.thePreviewNames…`, `WebPagesTest.aClientPageShows…` | Step 5 |
| A ticket changes hands after it was assigned | The main app is told by webhook, if `OWNER_CHANGE_WEBHOOK_URL` is set. A first assignment isn't sent (the main app already has the answer) | `RecordChangesTest.aChangeOfOwnerIsAnnounced…`, `OwnerChangeWebhookTest` | |
| `GET /health` | `up`, or 503 if the database is down. No key | `HttpContractTest.healthNeedsNoKey` | |

## 7. Not built yet

| What | Why it waits |
|---|---|
| **Weights**: agent capacity and client weight in least-loaded (`work = type weight × client weight`, `load = work ÷ capacity`, all 1 by default) | Ayush asked for an equal split. Needs Harshita's yes (Q18) |
| **Slack or email alerts** (nobody free, hand-over asked, escalations) | In-app notifications work. Slack is next (round 4) |
| **Change history** (who changed what) | Round 4 |
| Leave from Google Calendar or HR, working hours (beyond half days), teams inside teams | Later |

The owner-change webhook is built, but its payload is our guess until the main app team confirms it (Q19).
