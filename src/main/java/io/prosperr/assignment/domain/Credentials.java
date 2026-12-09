package io.prosperr.assignment.domain;

/** What sign-in needs: the account and its password hash. Kept apart so the hash goes nowhere else. */
public record Credentials(UserAccount account, String passwordHash) {}
