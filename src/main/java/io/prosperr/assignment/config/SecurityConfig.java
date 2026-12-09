package io.prosperr.assignment.config;

import static java.nio.charset.StandardCharsets.UTF_8;

import io.prosperr.assignment.api.ApiPaths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Two doors. The JSON API is for machines: no sessions, and ApiKeyInterceptor checks the key.
 * The web UI is for people: email + password, and what you can open depends on your role.
 */
@Configuration
public class SecurityConfig {

    private static final int WEEK_SECONDS = 7 * 24 * 60 * 60;

    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http.securityMatcher(ApiPaths.ALL)
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    /**
     * People stay signed in for a week, also across restarts: the remember-me cookie is signed with
     * {@code REMEMBER_ME_KEY}, or, when that isn't set, with a key made from the other secrets in .env.
     */
    @Bean
    @Order(2)
    SecurityFilterChain web(
            HttpSecurity http,
            @Value("${assignment.remember-me-key:}") String rememberMeKey,
            @Value("${assignment.main-app-api-key:}") String apiKey,
            @Value("${assignment.admin-password:}") String adminPassword) throws Exception {
        String key = rememberMeKey.isBlank() ? sha256("remember-me:" + apiKey + ":" + adminPassword) : rememberMeKey;
        return http.authorizeHttpRequests(requests -> requests
                        .requestMatchers("/health", "/login", "/error", "/app.css", "/app.js").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/ops/**").hasAnyRole("ADMIN", "SUPERVISOR")
                        .requestMatchers("/me/**").hasRole("AGENT")
                        .anyRequest().authenticated())
                .formLogin(login -> login.loginPage("/login").defaultSuccessUrl("/", true))
                .rememberMe(remember -> remember.key(key).alwaysRemember(true).tokenValiditySeconds(WEEK_SECONDS))
                .logout(logout -> logout.logoutSuccessUrl("/login?signedOut"))
                .build();
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
