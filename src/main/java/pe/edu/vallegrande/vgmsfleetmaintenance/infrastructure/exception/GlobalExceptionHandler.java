package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception;

import com.fasterxml.jackson.core.JsonParseException;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import pe.edu.vallegrande.vgmsfleetmaintenance.application.mapper.FieldNameMapper;
import pe.edu.vallegrande.vgmsfleetmaintenance.application.mapper.ValidationMessageMapper;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrderFallbackConstants;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.ApiResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception.custom.UpstreamServiceException;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Centralized global exception handler returning typed ApiResponse envelopes
 * with sanitized diagnostic logging and stable public error messages.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final int ERROR_REF_LENGTH = 8;
    private static final int MAX_SANITIZED_PATH_LENGTH = 120;
    private static final int MAX_CAUSE_DEPTH = 5;
    private static final String INVALID_INPUT_MESSAGE = "Invalid or missing request input";
    private static final String BAD_REQUEST_TITLE = "Bad Request";
    private static final String UNAUTHORIZED_TITLE = "Unauthorized";
    private static final String FORBIDDEN_TITLE = "Forbidden";
    private static final String NOT_FOUND_TITLE = "Not Found";
    private static final String METHOD_NOT_ALLOWED_TITLE = "Method Not Allowed";
    private static final String CONFLICT_TITLE = "Conflict";
    private static final String UNSUPPORTED_MEDIA_TYPE_TITLE = "Unsupported Media Type";
    private static final String UNPROCESSABLE_ENTITY_TITLE = "Unprocessable Entity";
    private static final String INTERNAL_SERVER_ERROR_TITLE = "Internal Server Error";
    private static final String BAD_GATEWAY_TITLE = "Bad Gateway";
    private static final String GENERIC_STATUS_TITLE = "Request Error";

    @ExceptionHandler(WebExchangeBindException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleValidation(WebExchangeBindException ex) {
        log.warn("Validation error - type: {}, errorCount: {}",
                ex.getClass().getSimpleName(), ex.getErrorCount());
        Map<String, String> fieldErrors = extractFieldErrors(ex);
        ApiResponse<Void> body = ApiResponse.validationError(
                HttpStatus.UNPROCESSABLE_ENTITY,
                UNPROCESSABLE_ENTITY_TITLE,
                "Validation constraints failed",
                fieldErrors);
        return Mono.just(ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(body));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getConstraintViolations().forEach(violation -> {
            String path = violation.getPropertyPath().toString();
            String field = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : path;
            errors.putIfAbsent(field, violation.getMessage());
        });
        return validationResponse(ex, errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleMethodValidation(HandlerMethodValidationException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getParameterValidationResults().forEach(result -> result.getResolvableErrors().forEach(error -> {
            String parameter = result.getMethodParameter().getParameterName();
            errors.putIfAbsent(parameter != null ? parameter : "parameter", error.getDefaultMessage());
        }));
        ex.getCrossParameterValidationResults().forEach(error ->
                errors.putIfAbsent("parameters", error.getDefaultMessage()));
        return validationResponse(ex, errors);
    }

    private Mono<ResponseEntity<ApiResponse<Void>>> validationResponse(Exception ex, Map<String, String> errors) {
        log.warn("Method validation error - type: {}, errorCount: {}", ex.getClass().getSimpleName(), errors.size());
        return Mono.just(buildValidationResponse(errors));
    }

    private ResponseEntity<ApiResponse<Void>> buildValidationResponse(Map<String, String> errors) {
        ApiResponse<Void> body = ApiResponse.validationError(
                HttpStatus.UNPROCESSABLE_ENTITY,
                UNPROCESSABLE_ENTITY_TITLE,
                "Validation constraints failed",
                errors);
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(body);
    }

    @ExceptionHandler(DomainException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleDomain(DomainException ex) {
        log.warn("Domain exception - type: {}, notFound: {}, conflict: {}",
                ex.getClass().getSimpleName(), ex.isNotFound(), ex.isConflict());
        if (ex.isConflict()) {
            return Mono.just(buildResponse(
                    HttpStatus.CONFLICT,
                    CONFLICT_TITLE,
                    DomainException.ACTIVE_ORDER_CONFLICT_MESSAGE));
        }
        if (ex.isNotFound()) {
            return Mono.just(buildResponse(
                    HttpStatus.NOT_FOUND,
                    NOT_FOUND_TITLE,
                    "Requested maintenance order was not found"));
        }
        return Mono.just(buildResponse(
                HttpStatus.UNPROCESSABLE_ENTITY,
                UNPROCESSABLE_ENTITY_TITLE,
                "Business rule violation or unprocessable entity"));
    }

    @ExceptionHandler(UpstreamServiceException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleUpstream(
            UpstreamServiceException ex, ServerWebExchange exchange) {
        String errorRef = generateErrorRef();
        String statusText = ex.getUpstreamStatus() != null ? String.valueOf(ex.getUpstreamStatus()) : "TRANSPORT";
        log.warn(
                "Upstream integration error [ref={}, method={}, path={}, type={}, operation={}, upstreamStatus={}, technicalCause={}]",
                errorRef, resolveMethod(exchange), resolveSanitizedPath(exchange),
                ex.getClass().getSimpleName(), ex.getOperation(), statusText, ex.getTechnicalCause());
        return Mono.just(buildResponse(
                HttpStatus.BAD_GATEWAY,
                BAD_GATEWAY_TITLE,
                "Upstream external service communication failed"));
    }

    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleException(
            Exception ex, ServerWebExchange exchange) {
        String errorRef = generateErrorRef();
        String method = resolveMethod(exchange);
        String path = resolveSanitizedPath(exchange);
        String type = ex.getClass().getSimpleName();

        ResponseEntity<ApiResponse<Void>> securityOrInput = resolveSecurityOrInputResponse(
                ex, errorRef, method, path, type);
        if (securityOrInput != null) {
            return Mono.just(securityOrInput);
        }
        return Mono.just(resolveStatusOrFallbackResponse(ex, errorRef, method, path, type));
    }

    private Map<String, String> extractFieldErrors(WebExchangeBindException ex) {
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            if (error instanceof FieldError fieldError) {
                String publicField = FieldNameMapper.getPublicFieldName(fieldError.getField());
                String publicMessage = ValidationMessageMapper.mapValidationMessage(fieldError.getDefaultMessage());
                fieldErrors.put(publicField, publicMessage);
            }
        });
        return fieldErrors;
    }

    private ResponseEntity<ApiResponse<Void>> resolveSecurityOrInputResponse(
            Exception ex, String errorRef, String method, String path, String type) {
        if (ex instanceof AccessDeniedException) {
            log.warn("Access denied [ref={}, method={}, path={}, type={}]", errorRef, method, path, type);
            return buildResponse(HttpStatus.FORBIDDEN, FORBIDDEN_TITLE, "Access denied: insufficient permissions");
        }
        if (ex instanceof AuthenticationException) {
            log.warn("Authentication failure [ref={}, method={}, path={}, type={}]", errorRef, method, path, type);
            return buildResponse(
                    HttpStatus.UNAUTHORIZED,
                    UNAUTHORIZED_TITLE,
                    "Authentication required or invalid credentials");
        }
        if (ex instanceof ServerWebInputException) {
            ServerWebInputException inputException = (ServerWebInputException) ex;
            if (!isUnreadableJsonBody(inputException)) {
                Map<String, String> errors = new HashMap<>();
                MethodParameter parameter = inputException.getMethodParameter();
                String field = parameter != null && parameter.getParameterName() != null
                        ? parameter.getParameterName()
                        : "request";
                errors.put(field, INVALID_INPUT_MESSAGE);
                log.warn("Invalid request input [ref={}, method={}, path={}, type={}]",
                        errorRef, method, path, type);
                return buildValidationResponse(errors);
            }
            log.warn("Unreadable JSON body [ref={}, method={}, path={}, type={}]", errorRef, method, path, type);
            return buildResponse(
                    HttpStatus.BAD_REQUEST,
                    BAD_REQUEST_TITLE,
                    "Malformed JSON request body");
        }
        return null;
    }

    private boolean isUnreadableJsonBody(ServerWebInputException ex) {
        MethodParameter parameter = ex.getMethodParameter();
        if (parameter == null || !parameter.hasParameterAnnotation(RequestBody.class)) {
            return false;
        }
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof JsonParseException) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    private ResponseEntity<ApiResponse<Void>> resolveStatusOrFallbackResponse(
            Exception ex, String errorRef, String method, String path, String type) {
        if (ex instanceof ResponseStatusException rse) {
            HttpStatus resolved = HttpStatus.resolve(rse.getStatusCode().value());
            HttpStatus status = resolved != null ? resolved : HttpStatus.INTERNAL_SERVER_ERROR;
            log.warn("Response status error [ref={}, method={}, path={}, status={}, type={}]",
                    errorRef, method, path, status.value(), type);
            return buildResponse(status, resolvePublicStatusTitle(status), resolvePublicStatusMessage(status));
        }
        if (ex instanceof DataIntegrityViolationException) {
            log.warn("Data integrity conflict [ref={}, method={}, path={}, type={}]", errorRef, method, path, type);
            return buildResponse(HttpStatus.CONFLICT, CONFLICT_TITLE, "Data integrity conflict in persistent storage");
        }
        log.error("Unhandled server error [ref={}, method={}, path={}, type={}, cause={}]",
                errorRef, method, path, type, resolveCauseType(ex));
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                INTERNAL_SERVER_ERROR_TITLE,
                "An unexpected error occurred");
    }

    private String generateErrorRef() {
        return UUID.randomUUID().toString().substring(0, ERROR_REF_LENGTH);
    }

    private String resolveMethod(ServerWebExchange exchange) {
        if (exchange == null || exchange.getRequest().getMethod() == null) {
            return MaintenanceOrderFallbackConstants.UNKNOWN_VALUE;
        }
        return exchange.getRequest().getMethod().name();
    }

    private String resolveSanitizedPath(ServerWebExchange exchange) {
        if (exchange == null) {
            return MaintenanceOrderFallbackConstants.UNKNOWN_VALUE;
        }
        String sanitized = exchange.getRequest().getPath().value().replaceAll("[\\r\\n\\t]", "_");
        return sanitized.length() > MAX_SANITIZED_PATH_LENGTH
                ? sanitized.substring(0, MAX_SANITIZED_PATH_LENGTH)
                : sanitized;
    }

    private String resolveCauseType(Throwable ex) {
        if (ex == null || ex.getCause() == null) {
            return "DIRECT";
        }
        Throwable cursor = ex.getCause();
        int depth = 0;
        while (cursor.getCause() != null && cursor.getCause() != cursor && depth < MAX_CAUSE_DEPTH) {
            cursor = cursor.getCause();
            depth++;
        }
        return cursor.getClass().getSimpleName();
    }

    private String resolvePublicStatusMessage(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> "Malformed request payload or invalid parameter format";
            case UNAUTHORIZED -> "Authentication required or invalid credentials";
            case FORBIDDEN -> "Access denied: insufficient permissions";
            case NOT_FOUND -> "Requested resource was not found";
            case METHOD_NOT_ALLOWED -> "HTTP method is not supported for this endpoint";
            case CONFLICT -> "Request conflicts with the current state of the resource";
            case UNSUPPORTED_MEDIA_TYPE -> "Unsupported media type in request";
            default -> "Request cannot be processed by the server";
        };
    }

    private String resolvePublicStatusTitle(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> BAD_REQUEST_TITLE;
            case UNAUTHORIZED -> UNAUTHORIZED_TITLE;
            case FORBIDDEN -> FORBIDDEN_TITLE;
            case NOT_FOUND -> NOT_FOUND_TITLE;
            case METHOD_NOT_ALLOWED -> METHOD_NOT_ALLOWED_TITLE;
            case CONFLICT -> CONFLICT_TITLE;
            case UNSUPPORTED_MEDIA_TYPE -> UNSUPPORTED_MEDIA_TYPE_TITLE;
            case UNPROCESSABLE_ENTITY -> UNPROCESSABLE_ENTITY_TITLE;
            case INTERNAL_SERVER_ERROR -> INTERNAL_SERVER_ERROR_TITLE;
            default -> GENERIC_STATUS_TITLE;
        };
    }

    private ResponseEntity<ApiResponse<Void>> buildResponse(HttpStatus status, String error, String message) {
        HttpStatus finalStatus = status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR;
        ApiResponse<Void> body = ApiResponse.error(finalStatus, error, message);
        return ResponseEntity.status(finalStatus).body(body);
    }
}
