"""Draws the ER diagrams by hand-placed layout, as standalone SVG files (fixed light colours, so they work in a
PDF, on GitHub and in the page)."""
import html
import math
from pathlib import Path

INK = "#1b1a18"
SOFT = "#6b675f"
LINE = "#8a857c"
HEAD = "#efe9df"
KEYC = "#b5361d"
FONT = "Schibsted Grotesk, Helvetica, Arial, sans-serif"
ROW = 21
HEADH = 30


def esc(text):
    return html.escape(str(text))


class Box:
    def __init__(self, x, y, w, h):
        self.x, self.y, self.w, self.h = x, y, w, h

    def side(self, where, at=0.5):
        x, y, w, h = self.x, self.y, self.w, self.h
        return {"left": (x, y + h * at, -1, 0), "right": (x + w, y + h * at, 1, 0),
                "top": (x + w * at, y, 0, -1), "bottom": (x + w * at, y + h, 0, 1)}[where]


class Diagram:
    def __init__(self, width, height, title):
        self.w, self.h, self.title = width, height, title
        self.back, self.front, self.boxes = [], [], {}

    # ---------- boxes ----------
    def table(self, name, x, y, cols, w=250, view=False):
        h = HEADH + ROW * len(cols) + 6
        box = Box(x, y, w, h)
        self.boxes[name] = box
        dash = ' stroke-dasharray="6 4"' if view else ""
        f = self.front
        f.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="5" fill="#fff" stroke="{INK}" '
                 f'stroke-width="1.3"{dash}/>')
        f.append(f'<path d="M{x} {y + 5}a5 5 0 0 1 5-5h{w - 10}a5 5 0 0 1 5 5v{HEADH - 5}h-{w}z" fill="{HEAD}"/>')
        f.append(f'<line x1="{x}" y1="{y + HEADH}" x2="{x + w}" y2="{y + HEADH}" stroke="{INK}" stroke-width="1"/>')
        label = name + ("  (view)" if view else "")
        f.append(f'<text x="{x + 12}" y="{y + 20}" font-weight="700" font-size="14" fill="{INK}">{esc(label)}</text>')
        for i, (col, typ, key) in enumerate(cols):
            ty = y + HEADH + 16 + i * ROW
            weight = ' font-weight="700"' if "PK" in key else ""
            f.append(f'<text x="{x + 12}" y="{ty}" font-size="12.5" fill="{INK}"{weight}>{esc(col)}</text>')
            f.append(f'<text x="{x + w * 0.5}" y="{ty}" font-size="11.5" fill="{SOFT}">{esc(typ)}</text>')
            if key:
                f.append(f'<text x="{x + w - 10}" y="{ty}" font-size="11" text-anchor="end" fill="{KEYC}" '
                         f'font-weight="600">{esc(key)}</text>')
        return box

    def entity(self, name, x, y, w=170, h=54, sub=None, stub=False):
        box = Box(x, y, w, h)
        self.boxes[name] = box
        fill = "#f4f1ec" if stub else "#fff"
        dash = ' stroke-dasharray="5 4"' if stub else ""
        self.front.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="6" fill="{fill}" stroke="{INK}" '
                          f'stroke-width="{1.1 if stub else 1.4}"{dash}/>')
        ty = y + h / 2 + (0 if sub else 5)
        self.front.append(f'<text x="{x + w / 2}" y="{ty}" text-anchor="middle" font-weight="700" '
                          f'font-size="{13 if stub else 15}" fill="{INK}">{esc(name)}</text>')
        if sub:
            self.front.append(f'<text x="{x + w / 2}" y="{ty + 16}" text-anchor="middle" font-size="11.5" '
                              f'fill="{SOFT}">{esc(sub)}</text>')
        return box

    # ---------- lines ----------
    def link(self, a, sa, b, sb, ea, eb, label=None, at_a=0.5, at_b=0.5, via=None, label_at=None, dashed=False,
             label_dx=0, label_dy=-6):
        """Connects box a (side sa) to box b (side sb). ea/eb: the end symbol next to a and b."""
        x1, y1, nx1, ny1 = self.boxes[a].side(sa, at_a)
        x2, y2, nx2, ny2 = self.boxes[b].side(sb, at_b)
        pts = [(x1, y1), (x1 + nx1 * 22, y1 + ny1 * 22)]
        end = (x2 + nx2 * 22, y2 + ny2 * 22)
        if via:
            pts += via
        else:
            (px, py), (qx, qy) = pts[-1], end
            if nx1 and nx2:  # side to side: across, then up or down, then across
                mid = (px + qx) / 2
                pts += [(mid, py), (mid, qy)]
            elif ny1 and ny2:
                mid = (py + qy) / 2
                pts += [(px, mid), (qx, mid)]
            elif nx1:
                pts += [(qx, py)]
            else:
                pts += [(px, qy)]
        pts += [end, (x2, y2)]
        clean = [pts[0]]
        for p in pts[1:]:
            if abs(p[0] - clean[-1][0]) > 0.5 or abs(p[1] - clean[-1][1]) > 0.5:
                clean.append(p)
        d = "M" + " L".join(f"{x:.1f} {y:.1f}" for x, y in clean)
        dash = ' stroke-dasharray="6 5"' if dashed else ""
        self.back.append(f'<path d="{d}" fill="none" stroke="{LINE}" stroke-width="1.4"{dash}/>')
        self.end_mark(x1, y1, nx1, ny1, ea)
        self.end_mark(x2, y2, nx2, ny2, eb)
        if label:
            if label_at is None:
                # middle of the longest segment
                best = max(range(len(clean) - 1), key=lambda i: math.dist(clean[i], clean[i + 1]))
                (ax, ay), (bx, by) = clean[best], clean[best + 1]
                lx, ly = (ax + bx) / 2, (ay + by) / 2
            else:
                lx, ly = label_at
            lx, ly = lx + label_dx, ly + label_dy
            tw = 6.6 * len(label) + 10
            self.front.append(f'<rect x="{lx - tw / 2}" y="{ly - 12}" width="{tw}" height="17" rx="3" '
                              f'fill="#fff" opacity="0.92"/>')
            self.front.append(f'<text x="{lx}" y="{ly}" text-anchor="middle" font-size="12" font-style="italic" '
                              f'fill="{SOFT}">{esc(label)}</text>')

    def end_mark(self, x, y, nx, ny, kind):
        """Crow's foot symbols. kind: one, zero_one, many (zero or many), one_many, none."""
        if kind == "none":
            return
        px, py = -ny, nx  # perpendicular
        out = []

        def bar(d):
            cx, cy = x + nx * d, y + ny * d
            out.append(f'<line x1="{cx + px * 7}" y1="{cy + py * 7}" x2="{cx - px * 7}" y2="{cy - py * 7}" '
                       f'stroke="{INK}" stroke-width="1.6"/>')

        def circle(d):
            cx, cy = x + nx * d, y + ny * d
            out.append(f'<circle cx="{cx}" cy="{cy}" r="4.6" fill="#fff" stroke="{INK}" stroke-width="1.5"/>')

        def foot():
            tip_x, tip_y = x + nx * 12, y + ny * 12
            for s in (-1, 0, 1):
                out.append(f'<line x1="{tip_x}" y1="{tip_y}" x2="{x + px * 8 * s}" y2="{y + py * 8 * s}" '
                           f'stroke="{INK}" stroke-width="1.6"/>')

        if kind == "one":
            bar(6), bar(12)
        elif kind == "zero_one":
            bar(6), circle(17)
        elif kind == "many":
            foot(), circle(18)
        elif kind == "one_many":
            foot(), bar(17)
        self.front.extend(out)

    def note(self, x, y, text, size=12, anchor="start", color=SOFT, weight="400"):
        self.front.append(f'<text x="{x}" y="{y}" font-size="{size}" text-anchor="{anchor}" fill="{color}" '
                          f'font-weight="{weight}">{esc(text)}</text>')

    def svg(self):
        return (f'<?xml version="1.0" encoding="UTF-8"?><svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {self.w} {self.h}" role="img" '
                f'aria-label="{esc(self.title)}" font-family="{FONT}">'
                f'<rect width="{self.w}" height="{self.h}" fill="#fff"/>'
                + "".join(self.back) + "".join(self.front) + "</svg>")


def legend():
    d = Diagram(1000, 150, "How to read the line ends")
    items = [("one", "exactly one"), ("zero_one", "zero or one"), ("one_many", "one or more"),
             ("many", "zero or more")]
    for i, (kind, words) in enumerate(items):
        x0 = 30 + i * 245
        d.back.append(f'<line x1="{x0}" y1="40" x2="{x0 + 110}" y2="40" stroke="{LINE}" stroke-width="1.4"/>')
        d.front.append(f'<rect x="{x0 + 110}" y="22" width="16" height="36" fill="{HEAD}" stroke="{INK}"/>')
        d.end_mark(x0 + 110, 40, -1, 0, kind)
        d.note(x0 + 63, 82, words, 14, "middle", INK, "700")
    d.note(30, 125, "The symbol next to a box tells you how many of that box can be on that side of the link.", 13)
    return d


def big_picture():
    d = Diagram(1180, 790, "The big picture")
    d.entity("Notification", 20, 40, 160, sub="alert for a login")
    d.entity("Login", 270, 40, 180, sub="manager, supervisor, agent")
    d.entity("Team", 580, 40, 180, sub="Claims, Refunds, Tax, Bugs")
    d.entity("Ticket type", 890, 40, 180, sub="claim, refund, tax, bug")
    d.entity("Client", 20, 260, 170, sub="Acme, Globex, Initech")
    d.entity("Agent", 580, 260, 180, sub="Asha, Ravi, Neha and more")
    d.entity("Leave", 980, 330, 170, sub="full or half day")
    d.entity("Ticket", 580, 500, 180, sub="from the main app")
    d.entity("Assignment log", 980, 500, 170, sub="every pick, with why")
    d.entity("Hand-over request", 160, 700, 190)
    d.entity("Checklist item", 580, 700, 180)
    d.entity("Note", 950, 700, 160)

    d.link("Login", "left", "Notification", "right", "one", "many", "gets", label_dy=-12)
    d.link("Team", "left", "Login", "right", "many", "many", "led / managed by", label_dy=-12)
    d.link("Team", "right", "Ticket type", "left", "many", "many", "is good at", label_dy=-12)
    d.link("Team", "bottom", "Agent", "top", "many", "many", "has", label_dx=24, label_dy=4)
    d.link("Login", "bottom", "Agent", "left", "zero_one", "zero_one", "signs in as", at_b=0.3,
           via=[(360, 276)], label_at=(360, 190))
    d.link("Client", "right", "Agent", "left", "many", "many", "works for", at_b=0.7, at_a=0.7)
    d.link("Agent", "right", "Ticket type", "bottom", "many", "many", "helps out with", at_a=0.3,
           via=[(980, 276)], label_at=(870, 276))
    d.link("Agent", "right", "Leave", "left", "one", "many", "takes", at_a=0.75, at_b=0.25,
           via=[(840, 300), (840, 343)], label_at=(900, 343))
    d.link("Client", "bottom", "Ticket", "left", "one", "many", "has", via=[(105, 527)], label_at=(330, 527))
    d.link("Agent", "bottom", "Ticket", "top", "zero_one", "many", "owns", at_b=0.5, label_dx=26, label_dy=4)
    d.link("Ticket type", "right", "Ticket", "top", "one", "many", "is the type of", at_a=0.5, at_b=0.85,
           via=[(1165, 67), (1165, 440), (733, 440)], label_at=(1000, 440))
    d.link("Ticket", "right", "Assignment log", "left", "one", "many", "is logged in", label_at=(870, 527))
    d.link("Ticket", "bottom", "Hand-over request", "top", "one", "many", "asked to hand over", at_a=0.2)
    d.link("Ticket", "bottom", "Checklist item", "top", "one", "many", "has", label_dx=22, label_dy=4)
    d.link("Ticket", "bottom", "Note", "top", "one", "many", "has", at_a=0.8)
    return d


A_COLS = {
    "clients": [("id", "text", "PK"), ("name", "text", ""), ("strategy", "text", ""), ("active", "boolean", ""),
                ("created_at", "timestamp", "")],
    "members": [("client_id", "text", "PK, FK"), ("agent_id", "text", "PK, FK"), ("position", "int", ""),
                ("active", "boolean", ""), ("added_at", "timestamp", "")],
    "agents": [("id", "text", "PK"), ("name", "text", ""), ("email", "text", ""), ("active", "boolean", ""),
               ("created_at", "timestamp", ""), ("back_at", "timestamp", "")],
    "leaves": [("id", "bigint", "PK"), ("agent_id", "text", "FK"), ("start_date", "date", ""),
               ("end_date", "date", ""), ("day_part", "text", ""), ("source", "text", ""),
               ("created_at", "timestamp", ""), ("cancelled_at", "timestamp", "")],
    "agent_ticket_types": [("agent_id", "text", "PK, FK"), ("ticket_type", "text", "PK, FK")],
    "ticket_types": [("code", "text", "PK"), ("name", "text", ""), ("weight", "int", ""), ("active", "boolean", "")],
    "agent_specialties": [("agent_id", "text", ""), ("ticket_type", "text", "")],
}


def part_a():
    d = Diagram(1180, 560, "Who works where")
    d.table("clients", 20, 30, A_COLS["clients"], 220)
    d.table("members", 330, 30, A_COLS["members"], 230)
    d.table("agents", 650, 30, A_COLS["agents"], 220)
    d.table("leaves", 950, 30, A_COLS["leaves"], 210)
    d.table("agent_specialties", 330, 340, A_COLS["agent_specialties"], 230, view=True)
    d.table("agent_ticket_types", 650, 340, A_COLS["agent_ticket_types"], 220)
    d.table("ticket_types", 950, 340, A_COLS["ticket_types"], 210)
    d.link("clients", "right", "members", "left", "one", "many", at_a=0.3, at_b=0.3)
    d.link("agents", "left", "members", "right", "one", "many", at_a=0.3, at_b=0.4)
    d.link("agents", "right", "leaves", "left", "one", "many", at_a=0.3, at_b=0.3)
    d.link("agents", "bottom", "agent_ticket_types", "top", "one", "many")
    d.link("ticket_types", "left", "agent_ticket_types", "right", "one", "many")
    d.link("agents", "bottom", "agent_specialties", "top", "none", "none", at_a=0.2, dashed=True)
    d.link("ticket_types", "bottom", "agent_specialties", "bottom", "none", "none", dashed=True,
           via=[(1055, 520), (445, 520)])
    d.note(330, 470, "A view, not a table: the ticket types", 12)
    d.note(330, 486, "an agent's teams are good at.", 12)
    return d


B_COLS = {
    "users": [("id", "bigint", "PK"), ("email", "text", ""), ("name", "text", ""), ("role", "text", ""),
              ("password_hash", "text", ""), ("active", "boolean", ""), ("agent_id", "text", "FK"),
              ("created_at", "timestamp", "")],
    "team_leads": [("team_id", "bigint", "PK, FK"), ("user_id", "bigint", "PK, FK")],
    "team_managers": [("team_id", "bigint", "PK, FK"), ("user_id", "bigint", "PK, FK")],
    "teams": [("id", "bigint", "PK"), ("name", "text", ""), ("created_at", "timestamp", "")],
    "team_agents": [("team_id", "bigint", "PK, FK"), ("agent_id", "text", "PK, FK")],
    "team_ticket_types": [("team_id", "bigint", "PK, FK"), ("ticket_type", "text", "PK, FK")],
    "team_clients": [("team_id", "bigint", "PK, FK"), ("client_id", "text", "PK, FK")],
}


def part_b():
    d = Diagram(1180, 560, "Teams and logins")
    d.entity("agents ", 30, 20, 200, 44, stub=True)
    d.table("users", 20, 130, B_COLS["users"], 220)
    d.table("team_leads", 340, 80, B_COLS["team_leads"], 200)
    d.table("team_managers", 340, 330, B_COLS["team_managers"], 200)
    d.table("teams", 630, 200, B_COLS["teams"], 200)
    d.table("team_agents", 900, 40, B_COLS["team_agents"], 200)
    d.table("team_ticket_types", 900, 215, B_COLS["team_ticket_types"], 200)
    d.table("team_clients", 900, 390, B_COLS["team_clients"], 200)
    d.link("agents ", "bottom", "users", "top", "zero_one", "zero_one", "signs in as", label_dx=48, label_dy=8)
    d.link("users", "right", "team_leads", "left", "one", "many", at_a=0.25)
    d.link("users", "right", "team_managers", "left", "one", "many", at_a=0.75)
    d.link("teams", "left", "team_leads", "right", "one", "many", at_a=0.3)
    d.link("teams", "left", "team_managers", "right", "one", "many", at_a=0.7)
    d.link("teams", "right", "team_agents", "left", "one", "many", at_a=0.25)
    d.link("teams", "right", "team_ticket_types", "left", "one", "many")
    d.link("teams", "right", "team_clients", "left", "one", "many", at_a=0.75)
    for name, label in [("team_agents", "→ agents"), ("team_ticket_types", "→ ticket_types"),
                        ("team_clients", "→ clients")]:
        b = d.boxes[name]
        d.note(b.x + 4, b.y + b.h + 18, label + " (see “Who works where”)", 11.5)
    d.note(340, 470, "Each team: a name, its agents, its leads (supervisors),", 12)
    d.note(340, 486, "its managers, what it's good at, and optionally which clients it hears about.", 12)
    return d


C_COLS = {
    "assignments": [("id", "bigint", "PK"), ("ticket_id", "text", ""), ("client_id", "text", "FK"),
                    ("agent_id", "text", "FK"), ("ticket_type", "text", ""), ("weight", "int", ""),
                    ("strategy", "text", ""), ("status", "text", ""), ("reason", "text", ""),
                    ("created_at", "timestamp", "")],
    "tickets": [("ticket_id", "text", "PK"), ("client_id", "text", "FK"), ("ticket_type", "text", ""),
                ("agent_id", "text", "FK"), ("status", "text", ""), ("priority", "text", ""),
                ("subject", "text", ""), ("customer", "text", ""), ("description", "text", ""),
                ("assigned_at", "timestamp", ""), ("updated_at", "timestamp", "")],
    "notifications": [("id", "bigint", "PK"), ("user_id", "bigint", "FK"), ("kind", "text", ""),
                      ("ticket_id", "text", ""), ("message", "text", ""), ("created_at", "timestamp", ""),
                      ("read_at", "timestamp", "")],
    "handover_requests": [("id", "bigint", "PK"), ("ticket_id", "text", "FK"), ("agent_id", "text", "FK"),
                          ("reason", "text", ""), ("status", "text", ""), ("answer", "text", ""),
                          ("decided_by", "bigint", "FK"), ("created_at", "timestamp", ""),
                          ("decided_at", "timestamp", "")],
    "subtasks": [("id", "bigint", "PK"), ("ticket_id", "text", "FK"), ("title", "text", ""),
                 ("done", "boolean", ""), ("position", "int", ""), ("created_at", "timestamp", "")],
    "ticket_notes": [("id", "bigint", "PK"), ("ticket_id", "text", "FK"), ("user_id", "bigint", "FK"),
                     ("author_name", "text", ""), ("author_role", "text", ""), ("body", "text", ""),
                     ("created_at", "timestamp", "")],
}


def part_c():
    d = Diagram(1180, 830, "Tickets and the log")
    d.entity("clients", 60, 20, 160, 44, stub=True)
    d.entity("agents", 520, 20, 160, 44, stub=True)
    d.entity("users", 960, 20, 160, 44, stub=True)
    d.table("assignments", 20, 130, C_COLS["assignments"], 240)
    d.table("tickets", 420, 130, C_COLS["tickets"], 250)
    d.table("notifications", 900, 130, C_COLS["notifications"], 240)
    d.table("handover_requests", 20, 560, C_COLS["handover_requests"], 250)
    d.table("subtasks", 420, 560, C_COLS["subtasks"], 230)
    d.table("ticket_notes", 760, 560, C_COLS["ticket_notes"], 240)
    d.link("clients", "bottom", "assignments", "top", "one", "many", at_a=0.5, at_b=(140 - 20) / 240)
    d.link("clients", "right", "tickets", "top", "one", "many", at_b=0.2, via=[(470, 42)])
    d.link("agents", "bottom", "tickets", "top", "zero_one", "many", at_a=0.625, at_b=0.8, label="owns",
           label_dx=26, label_dy=6)
    d.link("users", "bottom", "notifications", "top", "one", "many", at_a=0.375)
    d.link("users", "bottom", "ticket_notes", "top", "one", "many", at_a=0.8, at_b=0.8,
           via=[(1088, 110), (1160, 110), (1160, 520), (952, 520)])
    d.link("tickets", "bottom", "handover_requests", "top", "one", "many", at_a=0.2, at_b=0.6)
    d.link("tickets", "bottom", "subtasks", "top", "one", "many", at_a=0.5, at_b=0.3)
    d.link("tickets", "bottom", "ticket_notes", "top", "one", "many", at_a=0.85, at_b=0.3)
    d.note(270, 360, "no line on purpose:", 11.5, "start")
    d.note(270, 375, "the log keeps the ticket ID", 11.5, "start")
    d.note(270, 390, "as plain text, so it never", 11.5, "start")
    d.note(270, 405, "breaks or changes", 11.5, "start")
    d.note(20, 810, "Also: assignments.agent_id → agents (empty when nobody was free); "
                    "handover_requests.agent_id → agents and decided_by → users.", 11.5)
    return d


if __name__ == "__main__":
    out = Path(__file__).parent
    out.mkdir(exist_ok=True)  # writes next to this file
    for name, fn in [("legend", legend), ("big-picture", big_picture), ("who-works-where", part_a),
                     ("teams-and-logins", part_b), ("tickets-and-the-log", part_c)]:
        (out / f"{name}.svg").write_text(fn().svg())
    print("ok")
