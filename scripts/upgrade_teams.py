#!/usr/bin/env python3
"""Brings a database made by an older demo up to today's demo company, keeping every ticket and log row.

Run it after restarting the service with the new code (so the migrations have run):
    python3 scripts/upgrade_teams.py

It adds what's missing (the tax and bug ticket types, six agents, Kiran and Dev's logins, the four teams) and
updates what's there: teams the old demo made are renamed, not deleted. Running it again changes nothing.
"""
import sys

import demo
from demo import AGENTS, CLIENTS, CONFIG, PEOPLE, TEAMS, TICKET_TYPES, Person, api

# Older demo teams to rename into today's ones, newest name first
OLD_NAMES = {"Claims": ["Globex & Initech Claims", "Sam's team"],
             "Refunds": ["Refund specialists", "Acme Claims", "Gita's team"]}


def main():
    if not demo.up():
        sys.exit(f"The service isn't running at {demo.URL}. Start it first: ./mvnw spring-boot:run")
    status, clients = api("GET", "/clients")
    if status == 401:
        sys.exit("The API key doesn't match. Check MAIN_APP_API_KEY in .env")
    if not set(CLIENTS) <= {client["id"] for client in clients}:
        sys.exit("This isn't the demo company (Acme, Globex, Initech), so nothing was changed.")

    for code, name, weight in TICKET_TYPES:
        api("POST", "/ticket-types", {"code": code, "name": name, "weight": weight})
    _, existing = api("GET", "/agents")
    known = {agent["id"] for agent in existing}
    for agent, types in AGENTS.items():
        if agent in known:
            api("PATCH", f"/agents/{agent}", {"ticket_types": types})
        else:
            api("POST", "/agents", {"id": agent, "name": agent.title(), "ticket_types": types})
            print(f"Added {agent.title()}")
    for client, (_, members) in CLIENTS.items():
        _, current = api("GET", f"/clients/{client}")
        there = {member["agent_id"] for member in current["members"]}
        for agent in members:
            if agent not in there:
                api("POST", f"/clients/{client}/members", {"agent_id": agent})

    admin = Person(CONFIG.get("ADMIN_EMAIL"), CONFIG.get("ADMIN_PASSWORD"))
    ids = demo.people_ids(admin)
    for email, name, role in PEOPLE:
        if name not in ids:
            demo.add_login(admin, email, name, role)
            print(f"Added {name}'s login: {email}")
    for agent in AGENTS:
        demo.add_login(admin, f"{agent}@example.com", agent.title(), "AGENT", agent)
    ids = demo.people_ids(admin)
    missing = {lead for lead, _, _, _ in TEAMS.values()} | {manager for _, manager, _, _ in TEAMS.values()}
    if not missing <= ids.keys():
        sys.exit("Couldn't find " + ", ".join(sorted(missing - ids.keys())) + " on the Teams page, so the teams "
                 "weren't changed.")

    for name in TEAMS:
        print(f"{name}: " + demo.save_team(name, demo.team_body(name, ids), OLD_NAMES.get(name, ())))
    _, teams = api("GET", "/teams")
    leftover = [team["name"] for team in teams if team["name"] not in TEAMS]
    if leftover:
        print("Older teams still there (delete them on the Teams page if you don't need them): " + ", ".join(leftover))
    print()
    demo.print_org()
    print("\nDone. Tickets, leave and the assignment log are untouched. Refresh the browser.")


if __name__ == "__main__":
    main()
