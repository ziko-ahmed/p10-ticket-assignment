package io.prosperr.assignment.support;

import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * One Postgres for the whole test run: a Testcontainers container, or, without Docker,
 * any Postgres you point TEST_DATABASE_URL (plus _USERNAME and _PASSWORD) at.
 */
public final class TestDatabase {

    private static PostgreSQLContainer container;

    private TestDatabase() {}

    public static synchronized Map<String, Object> properties() {
        String url = System.getenv("TEST_DATABASE_URL");
        if (url != null) {
            return Map.of(
                    "spring.datasource.url", url,
                    "spring.datasource.username", System.getenv().getOrDefault("TEST_DATABASE_USERNAME", ""),
                    "spring.datasource.password", System.getenv().getOrDefault("TEST_DATABASE_PASSWORD", ""));
        }
        if (container == null) {
            container = new PostgreSQLContainer("postgres:17-alpine");
            container.start();
        }
        return Map.of(
                "spring.datasource.url", container.getJdbcUrl(),
                "spring.datasource.username", container.getUsername(),
                "spring.datasource.password", container.getPassword());
    }

    public static void reset(JdbcTemplate jdbc) {
        jdbc.execute("truncate notifications, handover_requests, tickets, assignments, leaves, members,"
                + " agent_ticket_types, teams, agents, clients, users restart identity cascade");
        jdbc.update("delete from ticket_types where code <> 'claim'");
        jdbc.update("update ticket_types set name = 'Claim', weight = 1, active = true where code = 'claim'");
    }
}
