package io.prosperr.assignment.config;

import io.prosperr.assignment.service.EscalationService;
import io.prosperr.assignment.service.TicketMoves;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Background checks. Every hour, not-started tickets of anyone on leave today move on (leave booked ahead starts
 * on a later morning). Every minute, anything that waited too long goes to the manager. Set either cron to "-" to
 * turn it off (the tests do).
 */
@Configuration
@EnableScheduling
class TicketMoveSchedule {

    private final TicketMoves moves;
    private final EscalationService escalations;

    TicketMoveSchedule(TicketMoves moves, EscalationService escalations) {
        this.moves = moves;
        this.escalations = escalations;
    }

    @Scheduled(cron = "${assignment.move-tickets-cron:0 0 * * * *}", zone = "${assignment.timezone:Asia/Kolkata}")
    void moveTicketsOffAgentsOnLeave() {
        moves.moveOffAgentsOnLeave();
    }

    @Scheduled(cron = "${assignment.escalation-cron:0 * * * * *}", zone = "${assignment.timezone:Asia/Kolkata}")
    void escalateOverdue() {
        escalations.escalateOverdue();
    }
}
