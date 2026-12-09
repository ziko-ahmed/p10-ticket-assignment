package io.prosperr.assignment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.Credentials;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.support.IntegrationTest;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserServiceTest extends IntegrationTest {

    @Autowired
    private UserService users;

    @Autowired
    private PasswordEncoder passwords;

    @Autowired
    private AgentService agents;

    @Test
    void emailsAreStoredInOneFormAndPasswordsOnlyAsHashes() {
        users.create("  Olivia@Example.COM ", "Olivia", Role.SUPERVISOR, "ops-pass-123");

        Credentials found = users.credentials("OLIVIA@example.com").orElseThrow();
        assertThat(found.account().email()).isEqualTo("olivia@example.com");
        assertThat(found.passwordHash()).isNotEqualTo("ops-pass-123");
        assertThat(passwords.matches("ops-pass-123", found.passwordHash())).isTrue();
    }

    @Test
    void badLoginsAreRefused() {
        users.create("olivia@example.com", "Olivia", Role.SUPERVISOR, "ops-pass-123");

        assertThatThrownBy(() -> users.create("olivia@example.com", "Again", Role.SUPERVISOR, "ops-pass-123"))
                .isInstanceOf(AlreadyExistsException.class);
        assertThatThrownBy(() -> users.create("not-an-email", "X", Role.SUPERVISOR, "ops-pass-123"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> users.create("short@example.com", "X", Role.SUPERVISOR, "short"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("8 characters");
    }

    @Test
    void theFirstAdminIsOnlyCreatedWhileNobodyCanSignIn() {
        assertThat(users.createFirstAdmin("admin@example.com", "admin-pass-123")).isTrue();
        assertThat(users.createFirstAdmin("second@example.com", "admin-pass-123")).isFalse();
        assertThat(users.listAll()).extracting(UserAccount::email).containsExactly("admin@example.com");
    }

    @Test
    void thereIsAlwaysAnActiveAdmin() {
        UserAccount admin = users.create("admin@example.com", "Admin", Role.ADMIN, "admin-pass-123");

        assertThatThrownBy(() -> users.update(admin.id(), "Admin", Role.SUPERVISOR, true))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> users.update(admin.id(), "Admin", Role.ADMIN, false))
                .isInstanceOf(InvalidRequestException.class);

        users.create("second@example.com", "Second", Role.ADMIN, "admin-pass-123");
        assertThat(users.update(admin.id(), "Admin", Role.SUPERVISOR, true).role()).isEqualTo(Role.SUPERVISOR);
    }

    @Test
    void anAgentLoginIsLinkedToItsAgent() {
        agents.create("asha", "Asha", null, Set.of());

        UserAccount asha = users.createAgentLogin("asha@example.com", "Asha", "asha", "agent-pass-123");

        assertThat(asha.role()).isEqualTo(Role.AGENT);
        assertThat(asha.agentId()).isEqualTo("asha");
        assertThat(users.credentials("asha@example.com").orElseThrow().account().agentId()).isEqualTo("asha");
    }

    @Test
    void agentLoginsNeedAnAgentAndThereIsOnePerAgent() {
        agents.create("asha", "Asha", null, Set.of());
        users.createAgentLogin("asha@example.com", "Asha", "asha", "agent-pass-123");

        assertThatThrownBy(() -> users.createAgentLogin("x@example.com", "X", null, "agent-pass-123"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Pick which agent this login is for");
        assertThatThrownBy(() -> users.createAgentLogin("x@example.com", "X", "nobody", "agent-pass-123"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> users.createAgentLogin("other@example.com", "Asha", "asha", "agent-pass-123"))
                .isInstanceOf(AlreadyExistsException.class)
                .hasMessage("This agent already has a login");
        assertThatThrownBy(() -> users.create("x@example.com", "X", Role.AGENT, "agent-pass-123"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void anAgentLoginCannotSwitchRole() {
        agents.create("asha", "Asha", null, Set.of());
        UserAccount asha = users.createAgentLogin("asha@example.com", "Asha", "asha", "agent-pass-123");
        UserAccount ops = users.create("ops@example.com", "Olivia", Role.SUPERVISOR, "ops-pass-123");

        assertThatThrownBy(() -> users.update(asha.id(), "Asha", Role.ADMIN, true))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> users.update(ops.id(), "Olivia", Role.AGENT, true))
                .isInstanceOf(InvalidRequestException.class);

        UserAccount renamed = users.update(asha.id(), "Asha K", Role.AGENT, false);
        assertThat(renamed.agentId()).isEqualTo("asha");
        assertThat(renamed.active()).isFalse();
    }
}
