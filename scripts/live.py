#!/usr/bin/env python3
"""Keeps tickets coming during the demo, the way the main app would.

    python3 scripts/live.py              a ticket every 4 seconds, to a random client
    python3 scripts/live.py --every 2    faster
    python3 scripts/live.py --count 20   stop after 20 tickets

Run it in a terminal you keep off-screen, after scripts/demo.py --setup-only. Stop it with Ctrl+C.
Try it still works alongside it. Needs only Python 3. Reads MAIN_APP_API_KEY from .env.
"""

import argparse
import random
import sys
import time
import urllib.error

from demo import CUSTOMERS, DESCRIPTIONS, SUBJECTS, URL, api, priority

FIRST_NUMBER = 5001  # Try it numbers its tickets from 1001, so the two never clash
# Roughly how tickets split by type; a type the database doesn't have yet is sent as a claim
SHARES = [("refund", 0.15), ("tax", 0.10), ("bug", 0.10)]


def clients():
    status, body = api("GET", "/clients")
    if status == 401:
        sys.exit("The API key doesn't match. Check MAIN_APP_API_KEY in .env")
    if not body:
        sys.exit("No clients yet. Run first: python3 scripts/demo.py --setup-only")
    return [client["id"] for client in body if client.get("active", True)]


def pick_type(client, types):
    """Tax and bug tickets only for Acme and Initech, where the Tax and Bug fixes teams work."""
    roll, total = random.random(), 0.0
    for code, share in SHARES:
        total += share
        if roll < total:
            usable = code in types and code in SUBJECTS and (code == "refund" or client != "globex")
            return code if usable else "claim"
    return "claim"


def ticket_types():
    _, body = api("GET", "/ticket-types")
    return {row["code"] for row in body or [] if row.get("active", True)}


def next_number():
    """Carries on after the last ticket an earlier run sent, so a re-run never repeats one."""
    _, log = api("GET", "/assignments")
    used = [int(row["ticket_id"].rsplit("-", 1)[1]) for row in log or []
            if row["ticket_id"].rsplit("-", 1)[-1].isdigit()]
    return max([n + 1 for n in used if n >= FIRST_NUMBER] + [FIRST_NUMBER])


def main():
    options = argparse.ArgumentParser(description="Keeps tickets coming during the demo.")
    options.add_argument("--every", type=float, default=4, help="seconds between tickets (default 4)")
    options.add_argument("--count", type=int, default=0, help="stop after this many tickets (default: never)")
    args = options.parse_args()

    try:
        ids, types = clients(), ticket_types()
    except urllib.error.URLError:
        sys.exit(f"The service isn't running at {URL}. Start it with ./mvnw spring-boot:run")
    print(f"Sending a ticket every {args.every:g} seconds to {', '.join(c.title() for c in ids)}. Ctrl+C to stop.\n")

    number, sent = next_number(), 0
    try:
        while not args.count or sent < args.count:
            client = random.choice(ids)
            ticket_type = pick_type(client, types)
            ticket = f"{client.upper()}-{number}"
            subject = random.choice(SUBJECTS[ticket_type])
            body = {"client_id": client, "ticket_id": ticket, "ticket_type": ticket_type, "subject": subject,
                    "customer": random.choice(CUSTOMERS), "description": DESCRIPTIONS.get(subject),
                    "priority": priority(number)}
            try:
                status, answer = api("POST", "/assign", body)
            except urllib.error.URLError:
                print(time.strftime("%H:%M:%S"), "  the service isn't answering, trying again…")
                time.sleep(args.every)
                continue
            number += 1
            sent += 1
            line = f"{time.strftime('%H:%M:%S')}  {ticket:<13} {body['subject'][:32]:<32}  "
            if status == 200:
                print(line + f"→ {answer['agent_name']}")
            elif status == 202:
                print(line + "→ \033[33mwaiting in the Queue\033[0m")
            else:
                print(line + f"→ {status} {answer.get('message', answer)}")
            time.sleep(args.every)
    except KeyboardInterrupt:
        pass
    print(f"\nStopped. Sent {sent} tickets.")


if __name__ == "__main__":
    main()
