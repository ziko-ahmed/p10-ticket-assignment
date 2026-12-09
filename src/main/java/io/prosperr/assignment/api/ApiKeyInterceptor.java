package io.prosperr.assignment.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.web.servlet.HandlerInterceptor;

/** Lets a request through only if it carries the main app's key in the X-API-Key header. */
public class ApiKeyInterceptor implements HandlerInterceptor {

    private final String expectedKey;

    public ApiKeyInterceptor(String expectedKey) {
        this.expectedKey = expectedKey;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (expectedKey == null || expectedKey.isBlank()) {
            throw new ApiException(503, "API_KEY_NOT_CONFIGURED", "MAIN_APP_API_KEY isn't set on the service");
        }
        String givenKey = request.getHeader("X-API-Key");
        if (givenKey == null || !MessageDigest.isEqual(bytes(givenKey), bytes(expectedKey))) {
            throw new ApiException(401, "INVALID_API_KEY", "Missing or wrong X-API-Key header");
        }
        return true;
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
