package io.prosperr.assignment.api;

import io.prosperr.assignment.service.AssignmentService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The assignment log, including "no agent" attempts. */
@RestController
public class AssignmentLogController {

    private final AssignmentService assignments;

    public AssignmentLogController(AssignmentService assignments) {
        this.assignments = assignments;
    }

    @GetMapping("/assignments")
    public List<AssignmentResponse> log(
            @RequestParam(name = "client_id", required = false) String clientId,
            @RequestParam(name = "agent_id", required = false) String agentId,
            @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate day) {
        return assignments.list(clientId, agentId, day).stream().map(AssignmentResponse::from).toList();
    }
}
