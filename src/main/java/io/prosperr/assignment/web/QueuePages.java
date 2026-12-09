package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.NotificationService;
import io.prosperr.assignment.service.QueueService;
import java.util.Optional;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The Queue: tickets nobody could take, and hand-over requests. */
@Controller
@RequestMapping("/ops")
public class QueuePages {

    private final QueueService queue;
    private final NotificationService notifications;

    public QueuePages(QueueService queue, NotificationService notifications) {
        this.queue = queue;
        this.notifications = notifications;
    }

    @GetMapping("/queue")
    public String queue(Model model) {
        model.addAttribute("queue", queue.view(me()));
        return "queue";
    }

    @PostMapping("/queue/tickets/{ticketId}/assign")
    public String assign(@PathVariable String ticketId, @RequestParam String agentId, RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/queue",
                () -> withWhom(ticketId, Optional.of(queue.assignFromQueue(me(), ticketId, agentId))));
    }

    /** From the dashboard: for an agent who can't ask, for example because they're suddenly off sick. */
    @PostMapping("/tickets/{ticketId}/reassign")
    public String reassign(
            @PathVariable String ticketId,
            @RequestParam(required = false) String agentId,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops",
                () -> withWhom(ticketId, queue.reassign(me(), ticketId, Flash.blankToNull(agentId))));
    }

    @PostMapping("/queue/handovers/{requestId}/approve")
    public String approve(
            @PathVariable long requestId,
            @RequestParam(required = false) String agentId,
            @RequestParam String ticketId,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/queue", () -> {
            Optional<Assignment> moved = queue.approve(me(), requestId, Flash.blankToNull(agentId));
            return "Approved. " + withWhom(ticketId, moved);
        });
    }

    @PostMapping("/queue/handovers/{requestId}/decline")
    public String decline(
            @PathVariable long requestId,
            @RequestParam(required = false) String answer,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/ops/queue", () -> {
            queue.decline(me(), requestId, answer);
            return "Declined. The ticket stays, and the agent sees your answer";
        });
    }

    @PostMapping("/queue/notifications/read")
    public String markRead() {
        notifications.markAllRead(me().id());
        return "redirect:/ops/queue";
    }

    private static String withWhom(String ticketId, Optional<Assignment> moved) {
        return moved.map(assignment -> ticketId + " is now with " + assignment.agentName())
                .orElse("Nobody else could take " + ticketId + ", so it's waiting in the Queue");
    }

    private static UserAccount me() {
        return CurrentUser.signedIn();
    }
}
