package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.DomainException;
import io.prosperr.assignment.domain.NoAvailableAgentException;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.domain.TicketType;
import io.prosperr.assignment.service.AssignmentService;
import io.prosperr.assignment.service.ClientService;
import io.prosperr.assignment.service.TicketRequest;
import io.prosperr.assignment.service.TicketService;
import io.prosperr.assignment.service.TicketTypeService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Stands in for the main app (R7): send tickets and see who gets each one, and why. */
@Controller
@RequestMapping("/ops/try")
public class TryItPage {

    private static final int MAX_TICKETS = 20;

    private final AssignmentService assignments;
    private final ClientService clients;
    private final TicketTypeService ticketTypes;
    private final TicketService tickets;

    public TryItPage(
            AssignmentService assignments,
            ClientService clients,
            TicketTypeService ticketTypes,
            TicketService tickets) {
        this.assignments = assignments;
        this.clients = clients;
        this.ticketTypes = ticketTypes;
        this.tickets = tickets;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("clients", clients.listAll().stream().filter(view -> view.client().active()).toList());
        model.addAttribute("ticketTypes", ticketTypes.listAll().stream().filter(TicketType::active).toList());
        return "try";
    }

    @PostMapping
    public String send(
            @RequestParam String client,
            @RequestParam String ticketType,
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) String customer,
            @RequestParam(defaultValue = "1") int count,
            RedirectAttributes flash) {
        List<TryResult> results = new ArrayList<>();
        long seen = tickets.count();
        for (int i = 0; i < Math.clamp(count, 1, MAX_TICKETS); i++) {
            long number = seen + i + 1;
            String ticketId = SampleTickets.id(client, number);
            String about =
                    Objects.requireNonNullElse(Flash.blankToNull(subject), SampleTickets.subject(ticketType, number));
            String who = Objects.requireNonNullElse(Flash.blankToNull(customer), SampleTickets.customer(number));
            try {
                Ticket.About details = new Ticket.About(about, who, SampleTickets.description(about),
                        SampleTickets.priority(number));
                Assignment assignment = assignments.assign(new TicketRequest(client, ticketId, ticketType, details));
                results.add(new TryResult(ticketId, about, who, assignment.agentName(), assignment.reason()));
            } catch (NoAvailableAgentException e) {
                results.add(new TryResult(ticketId, about, who, null, e.getMessage() + whoWasSkipped(e)));
            } catch (DomainException e) {
                flash.addFlashAttribute("error", e.getMessage());
                break;
            }
        }
        flash.addFlashAttribute("results", results);
        flash.addFlashAttribute("sent", Map.of("client", client, "ticketType", ticketType, "count", count));
        return "redirect:/ops/try";
    }

    private static String whoWasSkipped(NoAvailableAgentException e) {
        if (!(e.details().get("skipped") instanceof List<?> skipped) || skipped.isEmpty()) {
            return ": this client has no agents";
        }
        return ": " + skipped.stream().map(TryItPage::describe).collect(Collectors.joining(", "));
    }

    private static String describe(Object skipped) {
        return skipped instanceof Map<?, ?> skip ? skip.get("agent_name") + " (" + skip.get("why") + ")" : "";
    }
}
