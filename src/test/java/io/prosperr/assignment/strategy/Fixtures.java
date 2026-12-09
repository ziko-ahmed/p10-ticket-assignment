package io.prosperr.assignment.strategy;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Member;
import io.prosperr.assignment.domain.StrategyName;
import io.prosperr.assignment.support.TestTimes;
import java.time.Clock;

final class Fixtures {

    static final Clock CLOCK = Clock.fixed(TestTimes.MONDAY_10AM, TestTimes.IST);
    static final Client ACME = new Client("acme", "Acme", StrategyName.ROUND_ROBIN);
    static final Member ASHA = new Member("acme", new Agent("asha", "Asha"), 1);
    static final Member RAVI = new Member("acme", new Agent("ravi", "Ravi"), 2);
    static final Member NEHA = new Member("acme", new Agent("neha", "Neha"), 3);

    private Fixtures() {}
}
