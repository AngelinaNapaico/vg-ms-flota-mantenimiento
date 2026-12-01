package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception;

import com.fasterxml.jackson.core.JsonParseException;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.ConcealedAccessDeniedException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.ApiResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception.custom.SchemaInitializationException;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception.custom.UpstreamServiceException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class GlobalExceptionHandlerContractTest {

    private static final String NOT_FOUND_MESSAGE = "Requested maintenance order was not found";

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @ParameterizedTest
    @MethodSource("responseStatusCases")
    void preservesResponseStatusExceptionEnvelope(
            HttpStatus status,
            String title,
            String message) {
        ResponseStatusException exception = new ResponseStatusException(status, "private internal reason");

        assertEnvelope(
                handler.handleException(exception, null),
                status,
                title,
                message,
                null);
    }

    static Stream<Arguments> responseStatusCases() {
        return Stream.of(
                Arguments.of(HttpStatus.BAD_REQUEST, "Bad Request",
                        "Malformed request payload or invalid parameter format"),
                Arguments.of(HttpStatus.UNAUTHORIZED, "Unauthorized",
                        "Authentication required or invalid credentials"),
                Arguments.of(HttpStatus.FORBIDDEN, "Forbidden",
                        "Access denied: insufficient permissions"),
                Arguments.of(HttpStatus.NOT_FOUND, "Not Found",
                        "Requested resource was not found"),
                Arguments.of(HttpStatus.CONFLICT, "Conflict",
                        "Request conflicts with the current state of the resource"),
                Arguments.of(HttpStatus.UNPROCESSABLE_ENTITY, "Unprocessable Entity",
                        "Request cannot be processed by the server"),
                Arguments.of(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error",
                        "Request cannot be processed by the server"));
    }

    @Test
    void preservesConcealedAccessAsNotFoundEnvelope() {
        assertEnvelope(
                handler.handleDomain(new ConcealedAccessDeniedException(NOT_FOUND_MESSAGE)),
                HttpStatus.NOT_FOUND,
                "Not Found",
                NOT_FOUND_MESSAGE,
                null);
    }

    @Test
    void preservesUpstreamFailureAsBadGatewayEnvelope() {
        UpstreamServiceException exception = new UpstreamServiceException(
                "private upstream detail", "RESOURCE_LOOKUP", 503, "transport failure");

        assertEnvelope(
                handler.handleUpstream(exception, null),
                HttpStatus.BAD_GATEWAY,
                "Bad Gateway",
                "Upstream external service communication failed",
                null);
    }

    @Test
    void preservesSchemaInitializationFallbackAsInternalServerErrorEnvelope() {
        assertEnvelope(
                handler.handleException(new SchemaInitializationException(), null),
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal Server Error",
                "An unexpected error occurred",
                null);
    }

    @Test
    void preservesWebExchangeBindingValidationEnvelope() {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "resourcePlate", "must not be blank"));
        WebExchangeBindException exception = new WebExchangeBindException(null, bindingResult);

        assertEnvelope(
                handler.handleValidation(exception),
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Unprocessable Entity",
                "Validation constraints failed",
                Map.of("Placa del Vehículo", "Este campo es obligatorio"));
    }

    @Test
    void preservesMalformedInputAsUnprocessableValidationEnvelope() {
        assertEnvelope(
                handler.handleException(new ServerWebInputException("invalid request parameter format"), null),
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Unprocessable Entity",
                "Validation constraints failed",
                Map.of("request", "Invalid or missing request input"));
    }

    @Test
    void preservesMalformedJsonSyntaxAsBadRequestEnvelope() throws Exception {
        MethodParameter bodyParameter = new MethodParameter(
                getClass().getDeclaredMethod("acceptsJsonBody", String.class), 0);
        ServerWebInputException exception = new ServerWebInputException(
                "malformed JSON", bodyParameter, new JsonParseException(null, "malformed JSON"));

        assertEnvelope(
                handler.handleException(exception, null),
                HttpStatus.BAD_REQUEST,
                "Bad Request",
                "Malformed JSON request body",
                null);
    }

    @Test
    void preservesOrdinaryDomainFailureAsUnprocessableEnvelope() {
        assertEnvelope(
                handler.handleDomain(new DomainException("private business detail")),
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Unprocessable Entity",
                "Business rule violation or unprocessable entity",
                null);
    }

    @Test
    void preservesDomainNotFoundAsNotFoundEnvelope() {
        assertEnvelope(
                handler.handleDomain(DomainException.notFound("private lookup detail")),
                HttpStatus.NOT_FOUND,
                "Not Found",
                NOT_FOUND_MESSAGE,
                null);
    }

    @Test
    void preservesDomainConflictAsConflictEnvelope() {
        assertEnvelope(
                handler.handleDomain(DomainException.conflict("private conflict detail")),
                HttpStatus.CONFLICT,
                "Conflict",
                DomainException.ACTIVE_ORDER_CONFLICT_MESSAGE,
                null);
    }

    private void assertEnvelope(
            Mono<ResponseEntity<ApiResponse<Void>>> responseMono,
            HttpStatus expectedStatus,
            String expectedTitle,
            String expectedMessage,
            Map<String, String> expectedErrors) {
        StepVerifier.create(responseMono)
                .assertNext(response -> {
                    assertEquals(expectedStatus, response.getStatusCode());
                    ApiResponse<Void> body = response.getBody();
                    assertNotNull(body);
                    assertNotNull(body.timestamp());
                    assertEquals(expectedStatus.value(), body.status());
                    assertFalse(body.success());
                    assertEquals(expectedMessage, body.message());
                    assertNull(body.data());
                    assertEquals(expectedTitle, body.error());
                    assertEquals(expectedErrors, body.errors());
                })
                .verifyComplete();
    }

    @SuppressWarnings("unused")
    private void acceptsJsonBody(@RequestBody String body) {
    }
}
