package io.prosperr.assignment.web;

import io.prosperr.assignment.domain.Assignment;
import io.prosperr.assignment.domain.Ticket;
import io.prosperr.assignment.service.AgentService;
import io.prosperr.assignment.service.AssignmentService;
import io.prosperr.assignment.service.ClientService;
import io.prosperr.assignment.service.ClientView;
import io.prosperr.assignment.service.TicketService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AssignmentPages {

    private final AssignmentService assignments;
    private final ClientService clients;
    private final AgentService agents;
    private final TicketService tickets;
    private final Clock clock;

    public AssignmentPages(
            AssignmentService assignments,
            ClientService clients,
            AgentService agents,
            TicketService tickets,
            Clock clock) {
        this.assignments = assignments;
        this.clients = clients;
        this.agents = agents;
        this.tickets = tickets;
        this.clock = clock;
    }

    @GetMapping("/ops/assignments")
    public String log(
            @RequestParam(required = false) String client,
            @RequestParam(required = false) String agent,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate date,
            Model model) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        List<ClientView> allClients = clients.listAll();
        Map<String, String> clientNames = allClients.stream()
                .collect(Collectors.toMap(view -> view.client().id(), view -> view.client().name()));
        List<Assignment> log = assignments.list(Flash.blankToNull(client), Flash.blankToNull(agent), day);
        Map<String, Ticket> found = tickets.find(log.stream().map(Assignment::ticketId).toList());
        List<AssignmentRow> rows = log.stream()
                .map(assignment -> AssignmentRow.of(assignment, clientNames, found, clock.getZone()))
                .toList()
                .reversed();
        model.addAttribute("rows", rows);
        model.addAttribute("clients", allClients);
        model.addAttribute("agents", agents.listAll());
        model.addAttribute("client", client);
        model.addAttribute("agent", agent);
        model.addAttribute("day", day);
        return "assignments";
    }
}
