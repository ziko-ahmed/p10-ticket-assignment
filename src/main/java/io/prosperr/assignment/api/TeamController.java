package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.service.TeamService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/teams")
public class TeamController {

    private final TeamService teams;

    public TeamController(TeamService teams) {
        this.teams = teams;
    }

    @GetMapping
    public List<TeamResponse> list() {
        return teams.listAll().stream().map(TeamResponse::from).toList();
    }

    @GetMapping("/{teamId}")
    public TeamResponse get(@PathVariable long teamId) {
        return TeamResponse.from(teams.get(teamId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public TeamResponse create(@Valid @RequestBody TeamRequest body) {
        if (body.name() == null) {
            throw new InvalidRequestException("A team needs a name");
        }
        long id = teams.create(body.name()).id();
        return update(id, body);
    }

    @PatchMapping("/{teamId}")
    @Transactional
    public TeamResponse update(@PathVariable long teamId, @Valid @RequestBody TeamRequest body) {
        return TeamResponse.from(teams.update(teamId, body.name(), set(body.agentIds()), set(body.leadIds()),
                set(body.managerIds()), set(body.ticketTypes()), set(body.clientIds())));
    }

    @DeleteMapping("/{teamId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long teamId) {
        teams.delete(teamId);
    }

    private static <T> Set<T> set(List<T> values) {
        return values == null ? null : Set.copyOf(values);
    }
}
