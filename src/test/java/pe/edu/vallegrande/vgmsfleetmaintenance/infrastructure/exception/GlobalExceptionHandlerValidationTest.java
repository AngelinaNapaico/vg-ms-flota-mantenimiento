package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import jakarta.validation.constraints.Min;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.validation.method.MethodValidationResult;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.ApiResponse;
import reactor.test.StepVerifier;

class GlobalExceptionHandlerValidationTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsConstraintViolationExceptionTo422ValidationEnvelope() {
        @SuppressWarnings("unchecked")
        ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
        Path path = mock(Path.class);
        when(path.toString()).thenReturn("validatePage.page");
        when(violation.getPropertyPath()).thenReturn(path);
        when(violation.getMessage()).thenReturn("must be greater than or equal to 0");
        ConstraintViolationException exception = new ConstraintViolationException("invalid", Set.of(violation));

        StepVerifier.create(handler.handleConstraintViolation(exception))
                .assertNext(response -> {
                    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, response.getStatusCode());
                    ApiResponse<?> body = response.getBody();
                    assertNotNull(body);
                    assertEquals(422, body.status());
                    assertEquals("Unprocessable Entity", body.error());
                    assertEquals("Validation constraints failed", body.message());
                    assertFalse(body.success());
                    assertEquals("must be greater than or equal to 0", body.errors().get("page"));
                })
                .verifyComplete();
    }

    @Test
    void mapsHandlerMethodValidationExceptionTo422ValidationEnvelope() throws Exception {
        Method method = getClass().getDeclaredMethod("validatePage", int.class);
        MethodParameter methodParameter = new MethodParameter(method, 0);
        ParameterValidationResult parameterResult = new ParameterValidationResult(
                methodParameter,
                -1,
                List.of(new DefaultMessageSourceResolvable(new String[] { "page.invalid" }, null, "Page must not be negative")));
        MethodValidationResult validationResult = MethodValidationResult.create(
                this, method, List.of(parameterResult));
        HandlerMethodValidationException exception = new HandlerMethodValidationException(validationResult);

        StepVerifier.create(handler.handleMethodValidation(exception))
                .assertNext(response -> {
                    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, response.getStatusCode());
                    ApiResponse<?> body = response.getBody();
                    assertNotNull(body);
                    assertEquals(422, body.status());
                    assertEquals("Unprocessable Entity", body.error());
                    assertEquals("Validation constraints failed", body.message());
                    assertFalse(body.success());
                    assertEquals("Page must not be negative", body.errors().values().iterator().next());
                })
                .verifyComplete();
    }

    @SuppressWarnings("unused")
    private void validatePage(@Min(0) int page) {
    }
}
