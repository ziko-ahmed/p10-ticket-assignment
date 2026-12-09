package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.TicketType;
import io.prosperr.assignment.service.TicketTypeService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Admin only: the rules every assignment follows. */
@Controller
@RequestMapping("/admin")
public class RulesPages {

    private final TicketTypeService ticketTypes;

    public RulesPages(TicketTypeService ticketTypes) {
        this.ticketTypes = ticketTypes;
    }

    @GetMapping("/rules")
    public String rules(Model model) {
        model.addAttribute("ticketTypes", ticketTypes.listAll());
        model.addAttribute("deletable", ticketTypes.listAll().stream()
                .map(TicketType::code)
                .filter(ticketTypes::canDelete)
                .toList());
        model.addAttribute("strategies", StrategyName.values());
        model.addAttribute("defaultType", TicketType.DEFAULT_CODE);
        return "rules";
    }

    @PostMapping("/ticket-types")
    public String create(
            @RequestParam String code, @RequestParam String name, @RequestParam int weight, RedirectAttributes flash) {
        return Flash.outcome(flash, "/admin/rules", () -> {
            TicketType created = ticketTypes.create(code.strip(), name.strip(), weight);
            return "Added the " + created.name() + " ticket type";
        });
    }

    @PostMapping("/ticket-types/{code}/delete")
    public String delete(@PathVariable String code, RedirectAttributes flash) {
        return Flash.outcome(flash, "/admin/rules",
                () -> "Deleted the " + ticketTypes.delete(code).name() + " ticket type");
    }

    @PostMapping("/ticket-types/{code}")
    public String update(
            @PathVariable String code,
            @RequestParam String name,
            @RequestParam int weight,
            @RequestParam(defaultValue = "false") boolean active,
            RedirectAttributes flash) {
        return Flash.outcome(flash, "/admin/rules", () -> {
            TicketType updated = ticketTypes.update(code, name.strip(), weight, active);
            return "Saved " + updated.name();
        });
    }
}
