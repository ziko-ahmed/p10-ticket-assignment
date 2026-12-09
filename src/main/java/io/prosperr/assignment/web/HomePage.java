package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.UserAccount;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomePage {

    /** Agents land on their own tickets. The manager and supervisors land on the dashboard. */
    @GetMapping("/")
    public String home() {
        UserAccount me = CurrentUser.signedIn();
        return me != null && me.isAgent() ? "redirect:/me" : "redirect:/ops";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }
}
