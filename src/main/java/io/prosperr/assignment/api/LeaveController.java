package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.DayPart;
import io.prosperr.assignment.service.LeaveService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LeaveController {

    private final LeaveService leaves;

    public LeaveController(LeaveService leaves) {
        this.leaves = leaves;
    }

    @PostMapping("/agents/{agentId}/leaves")
    @ResponseStatus(HttpStatus.CREATED)
    public LeaveResponse mark(@PathVariable String agentId, @Valid @RequestBody MarkLeaveRequest body) {
        DayPart part = body.part() == null ? DayPart.FULL : WireNames.parse(DayPart.class, body.part(), "part");
        return LeaveResponse.from(leaves.mark(agentId, body.startDate(), body.endDate(), part));
    }

    @GetMapping("/agents/{agentId}/leaves")
    public List<LeaveResponse> upcoming(@PathVariable String agentId) {
        return leaves.upcoming(agentId).stream().map(LeaveResponse::from).toList();
    }

    /** Ends leave now: leave that hasn't started is cancelled, ongoing leave ends yesterday. */
    @DeleteMapping("/leaves/{leaveId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void end(@PathVariable long leaveId) {
        leaves.end(leaveId);
    }
}
