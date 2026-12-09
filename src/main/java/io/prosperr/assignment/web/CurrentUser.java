package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.service.EscalationService;
import io.prosperr.assignment.service.NotificationService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Puts the signed-in person on every page as {@code me}, so the menu can show what they may open. */
@ControllerAdvice(basePackageClasses = CurrentUser.class)
public class CurrentUser {

    private final NotificationService notifications;
    private final EscalationService escalation;

    public CurrentUser(NotificationService notifications, EscalationService escalation) {
        this.notifications = notifications;
        this.escalation = escalation;
    }

    @ModelAttribute("me")
    public UserAccount me() {
        return signedIn();
    }

    /** Unread notifications, shown next to Queue in the menu. Agents don't get any. */
    @ModelAttribute("unread")
    public long unread() {
        UserAccount me = signedIn();
        return me == null || !me.isStaff() ? 0 : notifications.unread(me.id());
    }

    /** How long something may wait before the manager hears, for the pages that explain it: "15 minutes". */
    @ModelAttribute("escalateAfter")
    public String escalateAfter() {
        return EscalationService.minutes(escalation.after());
    }

    /** The person behind this request, or null before sign-in. */
    static UserAccount signedIn() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LoginUser user) {
            return user.account();
        }
        return null;
    }
}
