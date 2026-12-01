package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.ApiResponse;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class GlobalExceptionHandlerGenericTitleTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void usesFixedGenericTitleForUnlistedStatus() {
        Mono<ResponseEntity<ApiResponse<Void>>> responseMono = handler.handleException(
                new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "private upstream reason"),
                null);

        StepVerifier.create(responseMono)
                .assertNext(response -> {
                    assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
                    ApiResponse<Void> body = response.getBody();
                    assertNotNull(body);
                    assertNotNull(body.timestamp());
                    assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), body.status());
                    assertFalse(body.success());
                    assertEquals("Request cannot be processed by the server", body.message());
                    assertNull(body.data());
                    assertEquals("Request Error", body.error());
                    assertNull(body.errors());
                })
                .verifyComplete();
    }
}
