package io.prosperr.assignment.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.context.WebApplicationContext;

/** The full service on a real Postgres, with an empty database and Monday 10am IST before every test. */
@SpringBootTest(properties = {"assignment.main-app-api-key=" + Api.KEY, "spring.docker.compose.enabled=false",
        "assignment.move-tickets-cron=-", "assignment.escalation-cron=-"})
@Import(TestClockConfig.class)
public abstract class IntegrationTest {

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected MutableClock clock;

    @Autowired
    protected WebApplicationContext context;

    protected Api api;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.properties().forEach((key, value) -> registry.add(key, () -> value));
    }

    @BeforeEach
    void freshState() {
        TestDatabase.reset(jdbc);
        clock.moveTo(TestTimes.MONDAY_10AM);
        api = Api.of(context);
    }
}
