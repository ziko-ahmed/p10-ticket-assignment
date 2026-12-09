# Note: the second method, and what's next

Ziko · Intern Project P-10 · December 2026

## How the second method works: least loaded today

When a ticket arrives for a client, the service:

1. **Finds who can take it.** These are the client's agents who are active and not on leave right now. A half day off counts for its half only. If any of them is a **specialist** in the ticket's type (they're in the team for it, like Refunds), only the specialists are considered; otherwise the others who help out with it.
2. **Counts each person's work today, across all their clients.** A ticket counts as 1. A ticket type can weigh more: a refund counts as 2 claims.
3. **Gives the ticket to whoever has the least.** Someone who starts late (back from leave, a morning off, or added today) is counted level with the least busy colleague who was already in, not at zero, so they aren't flooded to catch up. The reason shows it: `Neha 3 [3 added for starting late]`. If two people tie, it goes to whoever has waited longest since their last ticket.
4. **Writes down why.** For example: `least_loaded: least work today across all clients (Neha 2, Ravi 3, Asha 4)`.

**Worked example.** Asha works for Acme and Globex. This morning she got 3 Acme tickets and 2 Globex tickets, so her work today is 5. Ravi got 3 Acme tickets, and Neha got 2. The next Acme ticket goes to Neha, because she has the least (2). The one after that is a tie: Neha and Ravi both have 3, and Ravi waited longer, so it goes to Ravi. Round-robin would have given one of these to Asha, even though she is the busiest.

## Why this method

- **It fixes "fast work is punished."** It counts the tickets someone *received* today, not the tickets they still have open. Ravi clearing his tickets quickly doesn't make him look free, so he doesn't get more. Speed no longer changes anyone's share.
- **It's fair to people on two clients.** Round-robin runs separately for each client, so Asha takes a full turn on Acme *and* a full turn on Globex. Counting across clients evens that out.
- **It handles uneven tickets.** A refund takes more effort than a claim, so it can count for more.
- **It's easy to explain.** Every pick shows the counts it compared, so ops can check it at a glance.
- **It starts fresh each day.** A busy Monday doesn't punish anyone on Tuesday, and someone back from leave isn't flooded to "catch up".

Alternatives I rejected:
- **Fewest open tickets:** this punishes fast agents, which is exactly the problem in the brief.
- **Random:** this can't be explained or checked.
- **Skill scores or ratings:** there's no data for them yet.

## What I assumed

- **Today:** "today" means Indian time (IST), for leave and for counting. A half day is either the morning (before 1 pm) or the afternoon (from 1 pm).
- **Ticket IDs:** the main app sends a unique ticket ID. Sending the same ticket again gives the same answer, so a retry is safe and nothing is assigned twice.
- **Leave:**
  - Leave belongs to a person and covers all their clients.
  - Only dates are stored, never the reason.
  - Leave is never blocked, even when it leaves a client with nobody: a sick person must be able to go. We warn first instead.
- **Nobody available:** the service doesn't fail and doesn't pick someone anyway. It answers `202 in_queue` with a plain message, the ticket waits in a Queue, and a supervisor gives it to someone by hand. If nobody acts within 15 minutes, the manager is told.
- **Tickets on leave:** an agent who goes on leave hasn't started some of their tickets. Those move to someone else at once. Started tickets need a supervisor's OK to move.
- **Round-robin:** round-robin carries on after whoever got the client's last ticket. That's read from the log, so it survives restarts and roster changes. The order is the order agents were added to the client.
- **Ops:** "ops" became managers, supervisors and agents, organised in **teams by kind of work** (Claims, Refunds, Tax, Bug fixes), like a normal support floor. Being in a team makes you a specialist in its tickets; anyone can be in several teams. Teams also decide who hears about what.
- **Owner changes:** the service tells the main app with a webhook when a ticket changes hands after it was assigned, if a URL is set. The payload shape is our guess until the main app team says otherwise.
- **No AI at runtime:** the service doesn't use any AI service to run.

## What I'd build next

1. **Weights for capacity.** A part-timer could take half a share, and a key client could count for more. The design is ready, but it needs product to agree.
2. **Slack or email alerts** when a ticket waits or is escalated. Today's alerts are only in the app.
3. **Change history:** who changed which agent, leave or method, and when.
4. **Leave from Google Calendar or the HR system,** so nobody has to enter it twice.
