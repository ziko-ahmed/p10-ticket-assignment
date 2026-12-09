package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.domain.Leave;
import io.prosperr.assignment.domain.TicketStatus;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.LeaveService;
import io.prosperr.assignment.service.MarkedLeave;
import io.prosperr.assignment.service.QueueService;
import io.prosperr.assignment.service.TicketService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The agent portal. Every page works on the signed-in agent only: no agent ID ever comes from the request. */
@Controller
@RequestMapping("/me")
public class MyPages {

    private final TicketService tickets;
    private final LeaveService leaves;
    private final QueueService queue;
    private final Clock clock;

    public MyPages(TicketService tickets, LeaveService leaves, QueueService queue, Clock clock) {
        this.tickets = tickets;
        this.leaves = leaves;
        this.queue = queue;
        this.clock = clock;
    }

    @GetMapping
    public String myTickets(Model model) {
        model.addAttribute("desk", tickets.desk(agentId()));
        return "my-tickets";
    }

    @PostMapping("/tickets/{ticketId}/status")
    public String changeStatus(
            @PathVariable String ticketId,
            @RequestParam TicketStatus status,
            @RequestParam(defaultValue = "/me") String back,
            RedirectAttributes flash) {
        return Flash.outcome(flash, safe(back), () -> {
            tickets.changeOwnStatus(agentId(), ticketId, status);
            return ticketId + " is now " + status.label().toLowerCase(Locale.ROOT);
        });
    }

    @PostMapping("/tickets/{ticketId}/handover")
    public String askHandover(
            @PathVariable String ticketId,
            @RequestParam String reason,
            @RequestParam(defaultValue = "/me") String back,
            RedirectAttributes flash) {
        return Flash.outcome(flash, safe(back), () -> {
            queue.requestHandover(agentId(), ticketId, reason);
            return "Asked your supervisor to hand over " + ticketId + ". Keep it until they decide";
        });
    }

    @GetMapping("/leave")
    public String myLeave(Model model) {
        model.addAttribute("leaves", leaves.upcoming(agentId()));
        model.addAttribute("todayDate", LocalDate.now(clock));
        return "my-leave";
    }

    @PostMapping("/leave")
    public String markLeave(
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "FULL") DayPart part,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/me/leave", () -> {
            MarkedLeave marked = leaves.markAndMove(agentId(), start, end, part);
            return "You're on leave " + marked.leave().label()
                    + ". You get no tickets then, and your supervisor can see it" + marked.movedNote();
        });
    }

    @PostMapping("/leave/{leaveId}")
    public String changeLeave(
            @PathVariable long leaveId,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "FULL") DayPart part,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/me/leave", () -> {
            MarkedLeave changed = leaves.changeOwn(agentId(), leaveId, start, end, part);
            return "Your leave is now " + changed.leave().label() + changed.movedNote();
        });
    }

    @PostMapping("/leave/{leaveId}/end")
    public String endLeave(@PathVariable long leaveId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/me/leave", () -> {
            leaves.endOwn(agentId(), leaveId);
            return "Leave ended. You get tickets again from today";
        });
    }

    /** Forms say where to go back to: the board, or a ticket's page. Nothing outside /me. */
    private static String safe(String back) {
        return back.equals("/me") || back.startsWith("/me/tickets/") ? back : "/me";
    }

    private static String agentId() {
        UserAccount me = CurrentUser.signedIn();
        if (me == null || me.agentId() == null) {
            throw new IllegalStateException("The agent portal is only for agent logins");
        }
        return me.agentId();
    }
}
