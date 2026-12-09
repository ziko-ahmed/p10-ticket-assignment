package io.prosperr.assignment.web;

import io.prosperr.assignment.service.UserService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/** How sign-in finds a person by email. */
@Component
public class LoginUsers implements UserDetailsService {

    private final UserService users;

    public LoginUsers(UserService users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return users.credentials(email)
                .map(found -> new LoginUser(found.account(), found.passwordHash()))
                .orElseThrow(() -> new UsernameNotFoundException("No login for " + email));
    }
}
