package io.prosperr.assignment.api;

import java.util.Map;

public record ErrorResponse(String error, String message, Map<String, Object> details) {}
