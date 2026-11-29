package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Map;

/**
 * Uniform typed API envelope used across both successful REST responses and
 * centralized error handling.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        Instant timestamp,
        int status,
        boolean success,
        String message,
        T data,
        String error,
        Map<String, String> errors) {

    public static <T> ApiResponse<T> success(HttpStatus httpStatus, String message, T data) {
        int code = httpStatus != null ? httpStatus.value() : HttpStatus.OK.value();
        return new ApiResponse<>(Instant.now(), code, true, message, data, null, null);
    }

    public static ApiResponse<Void> error(HttpStatus httpStatus, String errorTitle, String message) {
        int code = httpStatus != null ? httpStatus.value() : HttpStatus.INTERNAL_SERVER_ERROR.value();
        return new ApiResponse<>(Instant.now(), code, false, message, null, errorTitle, null);
    }

    public static ApiResponse<Void> validationError(
            HttpStatus httpStatus,
            String errorTitle,
            String message,
            Map<String, String> fieldErrors) {
        int code = httpStatus != null ? httpStatus.value() : HttpStatus.UNPROCESSABLE_ENTITY.value();
        Map<String, String> safeErrors = fieldErrors != null ? Map.copyOf(fieldErrors) : Map.of();
        return new ApiResponse<>(Instant.now(), code, false, message, null, errorTitle, safeErrors);
    }
}
