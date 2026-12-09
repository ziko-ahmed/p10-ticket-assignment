# ER diagrams

The whole database (Postgres, Flyway `V1` to `V11`): 19 tables and one view. The same pictures, with notes, are in
[`ER-diagrams.pdf`](ER-diagrams.pdf).

## How to read the lines

![How to read the line ends](er/legend.svg)

Read a line from both ends. Two bars next to Client and a crow's foot next to Ticket: each ticket belongs to exactly
one client, and a client has zero or more tickets.

## 1. The big picture

![The big picture](er/big-picture.svg)

## 2. Who works where

![Who works where](er/who-works-where.svg)

## 3. Teams and logins

![Teams and logins](er/teams-and-logins.svg)

## 4. Tickets and the log

![Tickets and the log](er/tickets-and-the-log.svg)

## Notes

- **The log is append-only.** `assignments` keeps every pick, move and "nobody free" with its reason. A move marks the old row `MOVED` and adds a new one; nothing is edited or deleted. Its `ticket_id` has no foreign key on purpose, so the log stays true even if a ticket row changes.
- **Round-robin and least loaded read only this log.** Round-robin finds the client's last `ASSIGNED` row and the agent's `members.position`; least loaded sums today's `ASSIGNED` weights per agent. That's why both survive a restart.
- **`agent_specialties` is a view**, not a table: an agent is a specialist in every ticket type a team of theirs handles (`team_agents` joined to `team_ticket_types`).
- **Nothing with history is deleted.** Clients, agents and logins with tickets or log rows get `active = false` instead.
- **Teams, leads and managers are many-to-many**, so anyone can be in several teams; the link tables delete their rows with the team, agent or user (`on delete cascade`).

The diagrams are drawn by `er/draw.py` (`python3 docs/er/draw.py` rewrites the SVGs after a schema change).
