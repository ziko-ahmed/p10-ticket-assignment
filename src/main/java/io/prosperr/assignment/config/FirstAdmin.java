package io.prosperr.assignment.config;

import io.prosperr.assignment.domain.DomainException;
import io.prosperr.assignment.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Nobody can sign in to a fresh install, so the first admin comes from ADMIN_EMAIL and ADMIN_PASSWORD. */
@Component
class FirstAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FirstAdmin.class);

    private final UserService users;
    private final AssignmentProperties properties;

    FirstAdmin(UserService users, AssignmentProperties properties) {
        this.users = users;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        String email = properties.adminEmail();
        String password = properties.adminPassword();
        if (isBlank(email) || isBlank(password)) {
            if (users.listAll().isEmpty()) {
                log.warn("Nobody can sign in yet. Set ADMIN_EMAIL and ADMIN_PASSWORD to create the first admin.");
            }
            return;
        }
        try {
            if (users.createFirstAdmin(email, password)) {
                log.info("Created the first admin login: {}", email);
            }
        } catch (DomainException e) {
            log.error("Couldn't create the first admin: {}", e.getMessage());
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
