package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Agent;
import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.Credentials;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.NotFoundException;
import io.prosperr.assignment.domain.Role;
import io.prosperr.assignment.domain.Team;
import io.prosperr.assignment.domain.UserAccount;
import io.prosperr.assignment.domain.port.AgentRepository;
import io.prosperr.assignment.domain.port.TeamRepository;
import io.prosperr.assignment.domain.port.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserService {

    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository users;
    private final AgentRepository agents;
    private final TeamRepository teams;
    private final PasswordEncoder passwords;
    private final Clock clock;

    public UserService(
            UserRepository users,
            AgentRepository agents,
            TeamRepository teams,
            PasswordEncoder passwords,
            Clock clock) {
        this.users = users;
        this.agents = agents;
        this.teams = teams;
        this.passwords = passwords;
        this.clock = clock;
    }

    /** An admin or ops login. Agent logins are linked to their agent, so they use {@link #createAgentLogin}. */
    public UserAccount create(String email, String name, Role role, String password) {
        if (role == Role.AGENT) {
            throw new InvalidRequestException("Pick which agent this login is for");
        }
        return add(email, name, role, null, password);
    }

    /** A login for an agent, so they can see their own tickets and leave. One login per agent. */
    public UserAccount createAgentLogin(String email, String name, String agentId, String password) {
        if (agentId == null || agents.get(agentId).isEmpty()) {
            throw new InvalidRequestException("Pick which agent this login is for");
        }
        if (users.agentHasLogin(agentId)) {
            throw new AlreadyExistsException("This agent already has a login");
        }
        return add(email, name, Role.AGENT, agentId, password);
    }

    /** Creates the first admin, but only while nobody can sign in yet. */
    public boolean createFirstAdmin(String email, String password) {
        if (users.count() > 0) {
            return false;
        }
        create(email, "Admin", Role.ADMIN, password);
        return true;
    }

    @Transactional(readOnly = true)
    public List<UserAccount> listAll() {
        return users.listAll();
    }

    /** Active supervisor logins: who can lead a team. */
    @Transactional(readOnly = true)
    public List<UserAccount> supervisors() {
        return users.listAll().stream().filter(UserAccount::isSupervisor).filter(UserAccount::active).toList();
    }

    @Transactional(readOnly = true)
    public Optional<Credentials> credentials(String email) {
        return users.credentials(canonical(email));
    }

    public UserAccount update(long userId, String name, Role role, boolean active) {
        return update(userId, null, name, role, active);
    }

    /** A null email leaves it as it is. Someone whose role changes stops leading or managing teams. */
    public UserAccount update(long userId, String email, String name, Role role, boolean active) {
        UserAccount current = require(userId);
        if (current.isAgent() != (role == Role.AGENT)) {
            throw new InvalidRequestException("An agent login stays an agent login. Add a new login for other roles");
        }
        boolean staysActiveAdmin = role == Role.ADMIN && active;
        if (current.isAdmin() && current.active() && !staysActiveAdmin) {
            requireAnotherAdmin();
        }
        String login = email == null ? current.email() : validEmail(email);
        if (!login.equals(current.email()) && users.exists(login)) {
            throw new AlreadyExistsException("There's already a login for " + login);
        }
        UserAccount updated = new UserAccount(userId, login, requireName(name), role, current.agentId(), active);
        users.update(updated);
        if (role != current.role()) {
            leaveTeams(userId);
        }
        return updated;
    }

    /** Whether the login can be deleted for good: they never wrote a note or decided a hand-over. */
    @Transactional(readOnly = true)
    public boolean canDelete(long userId) {
        return !users.hasHistory(userId);
    }

    public UserAccount delete(long actingUserId, long userId) {
        UserAccount account = require(userId);
        if (actingUserId == userId) {
            throw new InvalidRequestException("You can't delete your own login");
        }
        if (account.isAdmin() && account.active()) {
            requireAnotherAdmin();
        }
        if (users.hasHistory(userId)) {
            throw new InvalidRequestException(account.name()
                    + " has notes or hand-over decisions on tickets, so they can't be deleted."
                    + " Deactivate them instead");
        }
        leaveTeams(userId);
        users.delete(userId);
        return account;
    }

    /** Active manager logins. */
    @Transactional(readOnly = true)
    public List<UserAccount> managers() {
        return users.listAll().stream().filter(UserAccount::isAdmin).filter(UserAccount::active).toList();
    }

    private void leaveTeams(long userId) {
        for (Team team : teams.listAll()) {
            if (team.leadIds().contains(userId) || team.managerIds().contains(userId)) {
                teams.update(team.withPeople(team.agentIds(), without(team.leadIds(), userId),
                        without(team.managerIds(), userId)));
            }
        }
    }

    private static Set<Long> without(Set<Long> ids, long id) {
        Set<Long> rest = new HashSet<>(ids);
        rest.remove(id);
        return rest;
    }

    private void requireAnotherAdmin() {
        if (activeAdmins() == 1) {
            throw new InvalidRequestException("There must always be at least one active admin");
        }
    }

    public UserAccount setPassword(long userId, String password) {
        UserAccount account = require(userId);
        users.setPasswordHash(userId, hash(password));
        return account;
    }

    private UserAccount add(String email, String name, Role role, String agentId, String password) {
        String login = validEmail(email);
        if (users.exists(login)) {
            throw new AlreadyExistsException("There's already a login for " + login);
        }
        return users.add(login, requireName(name), role, agentId, hash(password), Instant.now(clock));
    }

    @Transactional(readOnly = true)
    public Optional<UserAccount> find(long userId) {
        return users.get(userId);
    }

    private UserAccount require(long userId) {
        return users.get(userId).orElseThrow(() -> NotFoundException.of("User", userId));
    }

    private long activeAdmins() {
        return users.listAll().stream().filter(user -> user.isAdmin() && user.active()).count();
    }

    private String hash(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new InvalidRequestException("Passwords need at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        return passwords.encode(password);
    }

    private static String validEmail(String email) {
        String login = canonical(email);
        if (!login.matches("[^@\\s]+@[^@\\s]+")) {
            throw new InvalidRequestException("'" + email + "' isn't an email address");
        }
        return login;
    }

    private static String canonical(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidRequestException("A name is required");
        }
        return name.strip();
    }
}
