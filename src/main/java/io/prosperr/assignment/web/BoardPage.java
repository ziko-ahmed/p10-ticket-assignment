package io.prosperr.assignment.web;

import io.prosperr.assignment.service.TeamBoard.Filter;
import io.prosperr.assignment.service.TeamBoardService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** The supervisors' board: every ticket and who has it. Filters live in the URL, so a view can be bookmarked. */
@Controller
public class BoardPage {

    private final TeamBoardService board;

    public BoardPage(TeamBoardService board) {
        this.board = board;
    }

    @GetMapping("/ops/board")
    public String board(
            @RequestParam(required = false) String team,
            @RequestParam(required = false) String agent,
            @RequestParam(required = false) String client,
            Model model) {
        String pickedTeam = team == null && agent != null && !agent.isBlank() ? Filter.ALL : team;
        model.addAttribute("board", board.view(CurrentUser.signedIn(), pickedTeam, agent, client));
        return "board";
    }
}
