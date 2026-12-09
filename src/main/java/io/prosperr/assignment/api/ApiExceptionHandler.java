package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.AlreadyExistsException;
import io.prosperr.assignment.domain.DomainException;
import io.prosperr.assignment.domain.InvalidRequestException;
import io.prosperr.assignment.domain.NoAvailableAgentException;
import io.prosperr.assignment.domain.NotFoundException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Every JSON error leaves the service in one shape: {error, message, details}. Web pages have their own. */
@RestControllerAdvice(basePackageClasses = ApiExceptionHandler.class)
public class ApiExceptionHandler {

    @ExceptionHandler(DomainException.class)
    ResponseEntity<ErrorResponse> onDomainError(DomainException e) {
        int status = switch (e) {
            case NotFoundException notFound -> 404;
            case AlreadyExistsException alreadyExists -> 409;
            case NoAvailableAgentException noAgent -> 409;
            case InvalidRequestException invalid -> 422;
        };
        return error(status, e.code(), e.getMessage(), e.details());
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ErrorResponse> onApiError(ApiException e) {
        return error(e.status(), e.code(), e.getMessage(), Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> onInvalidBody(MethodArgumentNotValidException e) {
        List<Map<String, String>> errors = e.getBindingResult().getFieldErrors().stream()
                .map(field -> Map.of(
                        "field", snakeCase(field.getField()),
                        "message", String.valueOf(field.getDefaultMessage())))
                .toList();
        return error(422, "VALIDATION_ERROR", "The request isn't valid", Map.of("errors", errors));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ErrorResponse> onUnreadable(Exception e) {
        return error(422, "VALIDATION_ERROR", "The request isn't valid", Map.of());
    }

    private static ResponseEntity<ErrorResponse> error(
            int status, String code, String message, Map<String, Object> details) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message, details));
    }

    private static String snakeCase(String field) {
        return field.replaceAll("([A-Z])", "_$1").toLowerCase(Locale.ROOT);
    }
}
