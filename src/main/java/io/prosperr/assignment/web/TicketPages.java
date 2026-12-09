package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.Priority;
import io.prosperr.assignment.domain.Subtask;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.TicketService;
import io.prosperr.assignment.service.TicketWorkService;
import java.time.Clock;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * One ticket's page. Agents open their own at /me/tickets/{id}: they change its status, priority and checklist.
 * Supervisors and the manager open any at /ops/tickets/{id}: they read everything, change the priority and add
 * notes. Which tickets someone may open is decided in the service, never from the URL alone.
 */
@Controller
public class TicketPages {

    private final TicketWorkService work;
    private final TicketService tickets;
    private final Clock clock;

    public TicketPages(TicketWorkService work, TicketService tickets, Clock clock) {
        this.work = work;
        this.tickets = tickets;
        this.clock = clock;
    }

    @GetMapping({"/me/tickets/{ticketId}", "/ops/tickets/{ticketId}"})
    public String ticket(@PathVariable String ticketId, Model model) {
        UserAccount me = CurrentUser.signedIn();
        model.addAttribute("detail", work.detail(me, ticketId));
        model.addAttribute("base", base(me));
        model.addAttribute("priorities", Priority.values());
        model.addAttribute("zone", clock.getZone());
        return "ticket";
    }

    @PostMapping({"/me/tickets/{ticketId}/priority", "/ops/tickets/{ticketId}/priority"})
    public String priority(@PathVariable String ticketId, @RequestParam Priority priority, RedirectAttributes flash) {
        UserAccount me = CurrentUser.signedIn();
        return Flash.outcome(flash, page(me, ticketId), () -> {
            tickets.changePriority(me, ticketId, priority);
            return ticketId + " is now " + priority.label().toLowerCase(Locale.ROOT) + " priority";
        });
    }

    @PostMapping({"/me/tickets/{ticketId}/notes", "/ops/tickets/{ticketId}/notes"})
    public String note(@PathVariable String ticketId, @RequestParam String body, RedirectAttributes flash) {
        UserAccount me = CurrentUser.signedIn();
        return Flash.outcome(flash, page(me, ticketId), () -> {
            work.addNote(me, ticketId, body);
            return "Note added";
        });
    }

    @PostMapping("/me/tickets/{ticketId}/subtasks")
    public String addSubtask(@PathVariable String ticketId, @RequestParam String title, RedirectAttributes flash) {
        UserAccount me = CurrentUser.signedIn();
        return Flash.outcome(flash, page(me, ticketId), () -> {
            work.addSubtask(me, ticketId, title);
            return "Sub-task added";
        });
    }

    @PostMapping("/me/subtasks/{subtaskId}/toggle")
    public String toggle(
            @PathVariable long subtaskId, @RequestParam String ticketId, RedirectAttributes flash) {
        UserAccount me = CurrentUser.signedIn();
        return Flash.outcome(flash, page(me, ticketId), () -> {
            Subtask subtask = work.toggleSubtask(me, subtaskId);
            return subtask.done() ? "Done: " + subtask.title() : "Not done yet: " + subtask.title();
        });
    }

    @PostMapping("/me/subtasks/{subtaskId}/remove")
    public String remove(@PathVariable long subtaskId, @RequestParam String ticketId, RedirectAttributes flash) {
        UserAccount me = CurrentUser.signedIn();
        return Flash.outcome(flash, page(me, ticketId), () -> {
            work.removeSubtask(me, subtaskId);
            return "Sub-task removed";
        });
    }

    private static String base(UserAccount me) {
        return me.isAgent() ? "/me/tickets" : "/ops/tickets";
    }

    private static String page(UserAccount me, String ticketId) {
        return base(me) + "/" + ticketId;
    }
}
