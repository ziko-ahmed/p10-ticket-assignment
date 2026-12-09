#!/usr/bin/env python3
"""The demo, hands-free. See docs/DEMO.md.

    python3 scripts/demo.py --setup-only   create the clients, agents, teams and logins, then stop
    python3 scripts/demo.py                set up if needed, then play the whole demo slowly by itself
    python3 scripts/demo.py --step         the same, but wait for Enter before each step
    python3 scripts/demo.py --pace 6       slower (seconds between actions; default 4)

Keep the browser open as Sam on the Dashboard (and Neha on My tickets): the pages update by themselves.
The terminal prints a short caption for each step, to read out. Step 7 stops and restarts the service by
itself (on this Mac, port 8080), and everyone stays signed in. Needs only Python 3. Reads MAIN_APP_API_KEY,
ADMIN_EMAIL and ADMIN_PASSWORD from .env.
"""

import argparse
import datetime
import html
import http.cookiejar
import json
import os
import re
import shutil
import signal
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TODAY = datetime.date.today()
DEMO_PASSWORD = "demo-pass-1"
ESCALATE_MINUTES = os.environ.get("ESCALATE_AFTER_MINUTES", "2")


def settings():
    values = {}
    env = os.path.join(ROOT, ".env")
    if os.path.exists(env):
        for line in open(env, encoding="utf-8"):
            line = line.strip()
            if line and not line.startswith("#") and "=" in line:
                key, value = line.split("=", 1)
                values[key.strip()] = value.strip()
    wanted = ("SERVICE_URL", "MAIN_APP_API_KEY", "ADMIN_EMAIL", "ADMIN_PASSWORD")
    values.update({key: value for key, value in os.environ.items() if key in wanted})
    return values


CONFIG = settings()
URL = CONFIG.get("SERVICE_URL", "http://localhost:8080").rstrip("/")
KEY = CONFIG.get("MAIN_APP_API_KEY", "")
PACE = 4.0
STEP_BY_STEP = False


# ---------- talking to the service ----------

def api(method, path, body=None, key=True):
    """The main app's door: JSON with the API key. Returns (status, parsed body)."""
    request = urllib.request.Request(URL + path, method=method)
    if key:
        request.add_header("X-API-Key", KEY)
    data = None
    if body is not None:
        data = json.dumps(body).encode()
        request.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(request, data) as response:
            text = response.read().decode()
            return response.status, json.loads(text) if text else None
    except urllib.error.HTTPError as error:
        text = error.read().decode()
        return error.code, json.loads(text) if text else None


def up():
    try:
        api("GET", "/clients")
        return True
    except (urllib.error.URLError, ConnectionError):
        return False


class Person:
    """Someone using the web pages in their own browser session, the same way they would by hand."""

    def __init__(self, email, password=DEMO_PASSWORD):
        self.jar = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar))
        self.page("/login")
        landed = self.post("/login", {"username": email, "password": password}, from_page="/login")
        if "error" in landed.url:
            sys.exit(f"Couldn't sign in as {email}. Check the password.")

    def page(self, path):
        with self.opener.open(URL + path) as response:
            self.last = response.read().decode()
            return self.last

    def post(self, path, fields, from_page):
        token = re.search(r'name="_csrf" value="([^"]+)"', self.page(from_page)).group(1)
        data = urllib.parse.urlencode({**fields, "_csrf": token}).encode()
        response = self.opener.open(URL + path, data)
        self.last = response.read().decode()
        return response

    def submit(self, path, fields, from_page):
        """Posts a form and returns the message the page shows afterwards."""
        self.post(path, fields, from_page)
        found = re.search(r'role="(?:status|alert)"[^>]*>([^<]+)<', self.last)
        return html.unescape(found.group(1)) if found else ""


# ---------- captions and pacing ----------

def caption(number, title, brief, watch):
    if STEP_BY_STEP:
        input("\n  Press Enter for the next step… ")
    else:
        time.sleep(PACE * 1.5)
    print(f"\n\033[1;36m━━━ {number} · {title} \033[0m" + "━" * max(0, 58 - len(str(number)) - len(title)))
    if brief:
        print(f"  \033[1mWhat it shows:\033[0m {brief}")
    print(f"  \033[2mWatch: {watch}\033[0m")
    time.sleep(PACE)


def minutes(count):
    return "1 minute" if str(count) == "1" else f"{count} minutes"


def say(text):
    print("  " + text)


def beat(times=1.0):
    time.sleep(PACE * times)


_numbers = {}
SUBJECTS = {
    "claim": ["Parcel arrived damaged", "Item missing from my order", "Wrong size delivered",
              "Screen cracked on arrival", "Marked delivered but not received", "Late delivery compensation"],
    "refund": ["Refund for cancelled order", "Charged twice for one order", "Return picked up, no refund yet"],
    "tax": ["GST missing on my invoice", "Need a GST invoice with my company name", "TDS deducted twice"],
    "bug": ["App crashes at checkout", "Can't download my invoice PDF", "OTP never arrives"],
}
CUSTOMERS = ["Priya Sharma", "Rahul Verma", "Ananya Iyer", "Karan Mehta", "Sneha Reddy",
             "Arjun Nair", "Fatima Khan", "Vikas Gupta", "Meera Joshi", "Rohan Das"]
DESCRIPTIONS = {
    "Parcel arrived damaged": "The outer box was crushed and the item inside is cracked. "
                              "The customer has photos and wants a replacement.",
    "Item missing from my order": "The order had three items but only two arrived. The packing slip lists all three.",
    "Wrong size delivered": "Ordered a medium, received a large. The customer needs it before the weekend.",
    "Screen cracked on arrival": "The phone screen was cracked when the box was opened. Seal was intact.",
    "Marked delivered but not received": "Tracking says delivered yesterday at 6 pm, but nothing arrived. "
                                         "Neighbours haven't seen it either.",
    "Late delivery compensation": "The parcel arrived four days after the promised date. "
                                  "The customer is asking for the delivery fee back.",
    "Refund for cancelled order": "The order was cancelled within an hour of placing it, "
                                  "but no refund has shown up after a week.",
    "Charged twice for one order": "Two identical charges appear on the card statement for a single order.",
    "Return picked up, no refund yet": "The courier collected the return ten days ago. The refund hasn't arrived.",
    "GST missing on my invoice": "The invoice shows the total but no GST split. "
                                 "The customer needs it to claim input credit.",
    "Need a GST invoice with my company name": "The customer bought for their business "
                                               "and needs the GSTIN on the bill.",
    "TDS deducted twice": "The statement shows TDS taken on both the advance and the final payment.",
    "App crashes at checkout": "On Android 14 the app closes as soon as the customer taps Pay. Happens every time.",
    "Can't download my invoice PDF": "The download button spins and then shows a blank page.",
    "OTP never arrives": "Login OTP doesn't arrive by SMS. Tried three times over an hour.",
}


def priority(number):
    """Mostly normal, some high, the odd urgent or low one, so the board looks like a real day."""
    if number % 7 == 0:
        return "urgent"
    if number % 4 == 0:
        return "high"
    return "low" if number % 5 == 0 else "normal"


def send(client, count=1, ticket_type="claim"):
    """Sends tickets one by one, the way the main app would, and prints who got each one and why."""
    ids = []
    for _ in range(count):
        _numbers[client] = _numbers.get(client, 0) + 1
        number = sum(_numbers.values())
        ticket = f"{client.upper()}-{1000 + number}"
        subject = SUBJECTS[ticket_type][number % len(SUBJECTS[ticket_type])]
        customer = CUSTOMERS[number % len(CUSTOMERS)]
        status, body = api("POST", "/assign", {"client_id": client, "ticket_id": ticket, "ticket_type": ticket_type,
                                               "subject": subject, "customer": customer,
                                               "description": DESCRIPTIONS.get(subject), "priority": priority(number)})
        if status == 200:
            say(f"{ticket:<12} → \033[1m{body['agent_name']:<7}\033[0m {body['reason']}")
        elif status == 202:
            say(f"{ticket:<12} → \033[33mwaiting in the Queue\033[0m (202): {body['message']}")
        else:
            say(f"{ticket:<12} → {status} {body}")
        ids.append(ticket)
        beat(0.5)
    return ids


def team_id(name):
    _, teams = api("GET", "/teams")
    return [team["id"] for team in teams if team["name"] == name][0]


def leave_id(agent):
    _, leaves = api("GET", f"/agents/{agent}/leaves")
    return [leave for leave in leaves if leave["start_date"] <= TODAY.isoformat()][0]["id"]


# ---------- setup ----------

# The demo company: 3 clients, 10 agents, and teams by what they're good at. upgrade_teams.py reuses this.
TICKET_TYPES = [("refund", "Refund", 2), ("tax", "Tax query", 2), ("bug", "Bug report", 3)]
# agent: the types they take as a generalist (their teams' types count anyway)
AGENTS = {"asha": ["claim", "refund"], "ravi": ["claim"], "neha": ["claim"], "vikram": ["claim"],
          "kavya": ["refund"], "pooja": ["tax"], "farhan": ["tax"],
          "dhruv": ["bug"], "tanvi": ["bug"], "ishaan": ["bug"]}
CLIENTS = {"acme": ("round_robin", ["asha", "ravi", "neha", "kavya", "pooja", "dhruv", "tanvi"]),
           "globex": ("least_loaded", ["vikram", "asha"]),
           "initech": ("least_loaded", ["ravi", "vikram", "farhan", "ishaan"])}
PEOPLE = [("mira@example.com", "Mira", "ADMIN"), ("dev@example.com", "Dev", "ADMIN"),
          ("sam@example.com", "Sam", "SUPERVISOR"), ("gita@example.com", "Gita", "SUPERVISOR"),
          ("kiran@example.com", "Kiran", "SUPERVISOR")]
# team: (lead, manager, agents, the ticket types it handles)
TEAMS = {"Claims": ("Sam", "Mira", ["asha", "ravi", "neha", "vikram"], ["claim"]),
         "Refunds": ("Gita", "Dev", ["ravi", "kavya"], ["refund"]),
         "Tax": ("Kiran", "Dev", ["pooja", "farhan"], ["tax"]),
         "Bug fixes": ("Kiran", "Dev", ["dhruv", "tanvi", "ishaan"], ["bug"])}


def people_ids(admin):
    """User IDs by name, read from the Teams page (the API has no users list)."""
    page = admin.page("/ops/teams")
    return {name: int(value) for value, name in
            re.findall(r'name="(?:leadIds|managerIds)" value="(\d+)"[^>]*> <span>([^<]+)</span>', page)}


def add_login(admin, email, name, role, agent=""):
    return admin.submit("/admin/users", {"email": email, "name": name, "role": role, "agentId": agent,
                                         "password": DEMO_PASSWORD}, from_page="/admin/users")


def save_team(name, body, rename_from=()):
    """Updates the team called name, or else the first old name that exists (renaming it), or else adds it."""
    _, teams = api("GET", "/teams")
    by_name = {team["name"]: team["id"] for team in teams}
    for existing in (name, *rename_from):
        if existing in by_name:
            api("PATCH", f"/teams/{by_name[existing]}", body)
            return "renamed " + existing if existing != name else "updated"
    api("POST", "/teams", body)
    return "added"


def team_body(name, ids):
    lead, manager, agents, types = TEAMS[name]
    return {"name": name, "agent_ids": agents, "lead_ids": [ids[lead]], "manager_ids": [ids[manager]],
            "ticket_types": types, "client_ids": []}


def print_org():
    say("Acme (round-robin): Asha, Ravi, Neha, Kavya, Pooja, Dhruv, Tanvi")
    say("Globex (least loaded): Vikram, Asha      Initech (least loaded): Ravi, Vikram, Farhan, Ishaan")
    say("Teams: Claims (Sam leads, Mira manages): Asha, Ravi, Neha, Vikram")
    say("       Refunds (Gita, Dev): Ravi, Kavya     Tax (Kiran, Dev): Pooja, Farhan")
    say("       Bug fixes (Kiran, Dev): Dhruv, Tanvi, Ishaan")
    say("A team's agents are specialists in what it handles. Asha also helps out with refunds.")
    print(f"\nLogins (password {DEMO_PASSWORD} for everyone):")
    print("  Managers     mira@example.com (Claims), dev@example.com (Refunds, Tax, Bug fixes)")
    print("  Supervisors  sam@example.com (Claims), gita@example.com (Refunds), kiran@example.com (Tax, Bug fixes)")
    print("  Agents       neha@example.com, asha@, ravi@, vikram@, kavya@, pooja@, farhan@, dhruv@, tanvi@, ishaan@")


def setup():
    say("Creating the demo company…")
    for code, name, weight in TICKET_TYPES:
        api("POST", "/ticket-types", {"code": code, "name": name, "weight": weight})
    for agent, types in AGENTS.items():
        api("POST", "/agents", {"id": agent, "name": agent.title(), "ticket_types": types})
    for client, (method, members) in CLIENTS.items():
        api("POST", "/clients", {"id": client, "name": client.title(), "strategy": method})
        for agent in members:
            api("POST", f"/clients/{client}/members", {"agent_id": agent})

    admin = Person(CONFIG.get("ADMIN_EMAIL"), CONFIG.get("ADMIN_PASSWORD"))
    for email, name, role in PEOPLE:
        add_login(admin, email, name, role)
    for agent in AGENTS:
        add_login(admin, f"{agent}@example.com", agent.title(), "AGENT", agent)
    ids = people_ids(admin)
    if not ids:
        api("POST", "/teams", {"name": "Claims"})
        ids = people_ids(admin)
    for name in TEAMS:
        save_team(name, team_body(name, ids))
    print_org()


# ---------- the restart in step 7 ----------

def restart():
    """Stops the service on port 8080 and starts it again from this folder, so it keeps the same data."""
    if not re.match(r"https?://(localhost|127\.0\.0\.1)(:8080)?$", URL) or not shutil.which("lsof"):
        say("Restart the service yourself now: Ctrl+C in its terminal, then ./mvnw spring-boot:run")
        while up():
            time.sleep(1)
    else:
        pids = subprocess.run(["lsof", "-ti", "tcp:8080", "-sTCP:LISTEN"], capture_output=True, text=True).stdout.split()
        say("Stopping the service…")
        for pid in pids:
            os.kill(int(pid), signal.SIGTERM)
        while up():
            time.sleep(1)
        say("Starting it again…")
        os.makedirs(os.path.join(ROOT, "target"), exist_ok=True)
        log = open(os.path.join(ROOT, "target", "demo-app.log"), "w")
        env = dict(os.environ, ESCALATE_AFTER_MINUTES=ESCALATE_MINUTES)
        subprocess.Popen(["./mvnw", "-q", "spring-boot:run"], cwd=ROOT, env=env, stdout=log,
                         stderr=subprocess.STDOUT, start_new_session=True)
    for waited in range(240):
        if up():
            say(f"Back up after {waited} seconds. Same data, same logins (the pages sign you back in by themselves).")
            return
        time.sleep(1)
    sys.exit("The service didn't come back. See target/demo-app.log")


# ---------- the show ----------

def show():
    sam = Person("sam@example.com")

    caption("Step 1 of 7", "Send 6 Acme tickets",
            "they're shared between Asha, Ravi and Neha, in turn.",
            "Dashboard: Acme's ticket counts and Load today. Assignments: every pick with its reason.")
    send("acme", 6)

    caption("Step 2 of 7", "Neha is on leave today",
            "the next Acme tickets go only to Asha and Ravi.",
            "Dashboard: Neha's ring turns amber. Her not-started tickets move.")
    say(sam.submit("/ops/agents/neha/leaves", {"start": TODAY.isoformat(), "back": "/ops"}, from_page="/ops"))
    beat()
    send("acme", 4)

    caption("Step 3 of 7", "Neha's leave ends",
            "she gets tickets again.",
            "Dashboard: Neha is back in. She's in the rotation again.")
    say(sam.submit(f"/ops/leaves/{leave_id('neha')}/end", {"back": "/ops"}, from_page="/ops"))
    beat()
    send("acme", 3)

    caption("Step 4 of 7", "Asha is on leave",
            "Globex tickets all go to Vikram; Acme tickets go to Ravi and Neha.",
            "Dashboard: Asha amber on both Acme and Globex (she works for both).")
    say(sam.submit("/ops/agents/asha/leaves", {"start": TODAY.isoformat(), "back": "/ops"}, from_page="/ops"))
    beat()
    send("globex", 3)
    send("acme", 2)

    caption("Step 5 of 7", "Switch Acme to the second method: least loaded today",
            "each ticket goes to whoever has the least work today, across all their clients.",
            "Clients > Acme shows the new method. Each reason lists the counts it compared.")
    say("First, Initech sends 2 refunds. Ravi is the only one at Initech in the Refunds team,")
    say("so they're Ravi's (a refund counts as 2).")
    send("initech", 2, "refund")
    say(sam.submit("/ops/clients/acme/strategy", {"strategy": "LEAST_LOADED"}, from_page="/ops/clients/acme"))
    beat()
    send("acme", 3)
    say("Why: Ravi is busier today once his Initech work counts, so Neha gets the new Acme ones until they're even.")
    say("Round-robin would have gone Neha, Ravi, Neha: it only looks at Acme's own turn order.")
    say("Neha being off this morning doesn't flood her: she's counted level with the least busy colleague when she")
    say("came back. And it counts tickets received today, not still open, so being fast doesn't earn Ravi more work.")
    beat()

    caption("Step 6 of 7", "Every Globex agent on leave, then a Globex ticket",
            "the service answers clearly (202, waits in the Queue) instead of failing or picking someone anyway.",
            "Agents > Vikram warns he's the last one in. Dashboard: Globex 'Nobody available'. Queue count goes up.")
    warning = re.search(r"Vikram is the last one in today[^<]*", sam.page("/ops/agents/vikram"))
    if warning:
        say("Warning first: " + html.unescape(warning.group(0)))
    beat()
    say(sam.submit("/ops/agents/vikram/leaves", {"start": TODAY.isoformat(), "back": "/ops/agents/vikram"},
                   from_page="/ops/agents/vikram"))
    beat()
    send("globex", 1)

    caption("Step 7 of 7", "Restart the service",
            "the next round-robin ticket goes to the right person, not back to the start of the list.",
            "Assignments: who got the last ticket before, and who gets the next one after.")
    say(sam.submit("/ops/clients/acme/strategy", {"strategy": "ROUND_ROBIN"}, from_page="/ops/clients/acme"))
    beat()
    before = send("acme", 1)[0]
    _, ticket = api("GET", f"/tickets/{before}")
    say(f"Remember: {before} went to {ticket['agent_id'].title()}. Now the restart.")
    beat()
    restart()
    beat()
    send("acme", 1)
    say("It carried on from the last pick. Tickets, leave and logins are all still there.")

    print("\n\033[1mThat's the brief's demo check. Now the extras.\033[0m")
    sam = Person("sam@example.com")
    neha = Person("neha@example.com")

    caption("Extra 1", "The agent's board",
            "Neha sees only her own tickets on a board, moves one along, keeps a checklist and books half a day off.",
            "Neha's window: My tickets (the board), then the ticket's page, then My leave.")
    started = re.findall(r"/me/tickets/([A-Z]+-\d+)/status", neha.page("/me"))[0]
    say(neha.submit(f"/me/tickets/{started}/status", {"status": "IN_PROGRESS"}, from_page="/me"))
    beat()
    ticket_page = f"/me/tickets/{started}"
    for title in ["Call the courier", "Ask the customer for photos", "Send a replacement"]:
        say(neha.submit(f"{ticket_page}/subtasks", {"title": title}, from_page=ticket_page) + f": {title}")
        beat(0.5)
    first = re.search(r"/me/subtasks/(\d+)/toggle", neha.page(ticket_page)).group(1)
    say(neha.submit(f"/me/subtasks/{first}/toggle", {"ticketId": started}, from_page=ticket_page))
    say(neha.submit(f"{ticket_page}/notes", {"body": "Courier says it was dropped at the depot."},
                    from_page=ticket_page))
    beat()
    tomorrow = (TODAY + datetime.timedelta(days=1)).isoformat()
    say(neha.submit("/me/leave", {"start": tomorrow, "part": "AFTERNOON"}, from_page="/me/leave"))

    caption("Extra 2", "A supervisor takes a ticket from the Queue",
            "Sam was told because he leads Claims, the team for these tickets. "
            "He can pick anyone in, even from another client.",
            "Queue: the notifications and the waiting Globex tickets.")
    waiting = re.findall(r"/ops/queue/tickets/([A-Z]+-\d+)/assign", sam.page("/ops/queue"))
    if waiting:
        say(sam.submit(f"/ops/queue/tickets/{waiting[0]}/assign", {"agentId": "ravi"}, from_page="/ops/queue"))

    caption("Extra 3", "A hand-over goes to the lead of the agent's team",
            "Neha asks to hand over her started claim. She's in Claims, so Sam is told, not Gita or Kiran.",
            "Neha's window: the hand-over. Sam's Queue: the request.")
    say(sam.submit(f"/ops/tickets/{started}/notes", {"body": "Thanks. Offer a replacement, not a refund."},
                   from_page=f"/ops/tickets/{started}") + " (Sam, on the same ticket)")
    beat()
    say(neha.submit(f"/me/tickets/{started}/handover", {"reason": "Going home sick"}, from_page=ticket_page))
    beat(1.5)
    request = re.search(r"/ops/queue/handovers/(\d+)/approve", sam.page("/ops/queue"))
    if request:
        say("Sam approves: " + sam.submit(f"/ops/queue/handovers/{request.group(1)}/approve",
                                          {"agentId": "", "ticketId": started}, from_page="/ops/queue"))
    say("Gita's Queue doesn't have it: she leads Refunds, and this is a claim.")

    caption("Extra 4", "Escalation to the manager",
            f"anything left in the Queue for {minutes(ESCALATE_MINUTES)} goes up to Mira (15 minutes normally).",
            "Queue: the 'Escalated' tags. Dashboard: the escalated count. Mira's Queue: the messages.")
    mira = Person("mira@example.com")
    deadline = time.time() + int(ESCALATE_MINUTES) * 60 + 90
    while time.time() < deadline:
        messages = re.findall(r"(Escalated: [^<]+)<", mira.page("/ops/queue"))
        if messages:
            for message in messages[:3]:
                say("Mira got: " + html.unescape(message))
            break
        print(f"\r  Waiting for the Globex tickets to pass {minutes(ESCALATE_MINUTES)}…", end="", flush=True)
        time.sleep(5)
    else:
        say("Nothing escalated yet: the service was started without ESCALATE_AFTER_MINUTES=2, so it waits 15 minutes.")

    caption("Extra 5", "The supervisors' board",
            "every ticket and who has it: the Queue first, then each agent's columns. Sam starts on the teams he leads.",
            "Sam's window: Board. Switch Team to Everyone, or pick an agent or a client. Open any card.")
    beat(2)

    caption("Extra 6", "Teams by what they're good at",
            "Refunds go to the Refunds team, tax queries to Tax, bug reports to Bug fixes, each at the client.",
            "Teams page: Claims, Refunds, Tax, Bug fixes. Ravi is in two teams; Kiran leads two.")
    say(sam.submit(f"/ops/leaves/{leave_id('asha')}/end", {"back": "/ops"}, from_page="/ops") + " (Asha is back)")
    beat()
    send("acme", 2, "refund")
    say("Ravi and Kavya, the Refunds team at Acme. Asha helps out with refunds, but only when neither is free.")
    beat()
    send("acme", 1, "tax")
    send("acme", 1, "bug")
    say("Pooja (Tax) and the Bug fixes team. A refund waiting in the Queue would go to Gita and escalate to Dev,")
    say("a tax or bug ticket to Kiran and Dev, and a claim to Sam and Mira.")
    beat()

    caption("The end", "The dashboard",
            "one page for the whole day: numbers, clients, load, tickets per day, leave this week, teams.",
            "Dashboard, top to bottom.")
    print("\n\033[1mThat's everything. Thanks!\033[0m")
    print("The service keeps running. To stop it: kill $(lsof -ti tcp:8080)")


def main():
    global PACE, STEP_BY_STEP
    options = argparse.ArgumentParser(description="The hands-free demo. See docs/DEMO.md.")
    options.add_argument("--setup-only", action="store_true", help="create the demo data and logins, then stop")
    options.add_argument("--step", action="store_true", help="wait for Enter before each step")
    options.add_argument("--pace", type=float, default=4, help="seconds between actions (default 4)")
    args = options.parse_args()
    PACE, STEP_BY_STEP = args.pace, args.step

    if not up():
        sys.exit(f"The service isn't running at {URL}. Start it with: ESCALATE_AFTER_MINUTES=2 ./mvnw spring-boot:run")
    status, clients = api("GET", "/clients")
    if status == 401:
        sys.exit("The API key doesn't match. Check MAIN_APP_API_KEY in .env")
    _, log = api("GET", "/assignments")
    if not clients:
        setup()
    elif args.setup_only or log:
        sys.exit("The database isn't empty. Stop the service first (Ctrl+C, or: kill $(lsof -ti tcp:8080)),\n"
                 "then run: docker compose down\nthen start it again: ESCALATE_AFTER_MINUTES=2 ./mvnw spring-boot:run")
    if args.setup_only:
        print("\nNow sign in: Sam in a normal window, Neha in a private one. Then run: python3 scripts/demo.py")
        return

    print("\nThe demo starts in a few seconds. Keep Sam's Dashboard on screen. Ctrl+C stops it.")
    try:
        show()
    except KeyboardInterrupt:
        print("\nStopped.")


if __name__ == "__main__":
    main()
