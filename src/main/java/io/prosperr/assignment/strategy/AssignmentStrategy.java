package io.prosperr.assignment.strategy;

import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.port.AssignmentHistory;
import java.util.List;

public interface AssignmentStrategy {

    StrategyName name();

    /** candidates: non-empty, eligible, in position order. Returns one of them, with a reason. */
    Pick pick(Client client, List<Member> candidates, AssignmentHistory history);
}
