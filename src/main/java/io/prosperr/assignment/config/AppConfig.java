package io.prosperr.assignment.config;

import io.prosperr.assignment.strategy.LeastLoaded;
import io.prosperr.assignment.strategy.RoundRobin;
import io.prosperr.assignment.strategy.StrategyRegistry;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(AssignmentProperties.class)
public class AppConfig {

    /** The one clock the whole service reads. CLOCK_OVERRIDE pins it, for demos only. */
    @Bean
    Clock clock(AssignmentProperties properties) {
        ZoneId zone = ZoneId.of(properties.timezone());
        String override = properties.clockOverride();
        if (override == null || override.isBlank()) {
            return Clock.system(zone);
        }
        return Clock.fixed(OffsetDateTime.parse(override).toInstant(), zone);
    }

    /** Adding a third assignment method means adding it to this list. */
    @Bean
    StrategyRegistry strategies(Clock clock) {
        return new StrategyRegistry(List.of(new RoundRobin(), new LeastLoaded(clock)));
    }
}
