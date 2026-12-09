package io.prosperr.assignment.web;

import io.prosperr.assignment.service.DashboardService;
import io.prosperr.assignment.service.DashboardView;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** The manager's and supervisors' home: everything that is happening today, on one page. */
@Controller
public class DashboardPage {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH);
    private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH);

    private final DashboardService dashboard;

    public DashboardPage(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/ops")
    public String dashboard(Model model) {
        DashboardView view = dashboard.view(CurrentUser.signedIn());
        model.addAttribute("dash", view);
        model.addAttribute("queue", view.queue());
        model.addAttribute("dayLabel", DAY.format(view.date()));
        model.addAttribute("weekdays", view.week().days().stream().map(WEEKDAY::format).toList());
        model.addAttribute("pastDays", view.perDay().days().stream().map(WEEKDAY::format).toList());
        return "dashboard";
    }
}
