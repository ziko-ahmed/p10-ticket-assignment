package io.prosperr.assignment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "assignment")
public record AssignmentProperties(
        String timezone, String mainAppApiKey, String clockOverride, String adminEmail, String adminPassword) {}
