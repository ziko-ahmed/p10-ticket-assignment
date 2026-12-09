package io.prosperr.assignment.strategy;

import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.domain.port.AssignmentHistory;
import io.prosperr.assignment.domain.port.LastServed;
import java.util.List;
import java.util.Optional;

public final class RoundRobin implements AssignmentStrategy {

    @Override
    public StrategyName name() {
        return StrategyName.ROUND_ROBIN;
    }

    @Override
    public Pick pick(Client client, List<Member> candidates, AssignmentHistory history) {
        Optional<LastServed> last = history.lastServed(client.id());
        if (last.isEmpty()) {
            return new Pick(candidates.getFirst(), "round_robin: first in the rotation");
        }

        int lastPosition = last.get().position();
        Member chosen = candidates.stream()
                .filter(member -> member.position() > lastPosition)
                .findFirst()
                .orElse(candidates.getFirst());
        return new Pick(chosen, "round_robin: next in the rotation after " + last.get().agentName());
    }
}
