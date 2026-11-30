package pe.edu.vallegrande.vgmsfleetmaintenance.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.ConcealedAccessDeniedException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.AuthClientPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.MaintenanceOrderRepositoryPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.MaintenanceType;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.ApiResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception.GlobalExceptionHandler;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class MaintenanceOrderAccessOwnershipPrivacyTest {

    private static final String NOT_FOUND_MESSAGE = "Requested maintenance order was not found";

    @Mock
    private AuthClientPort authClientPort;

    @Mock
    private MaintenanceOrderRepositoryPort repositoryPort;

    private MaintenanceOrderAccessService accessService;
    private final GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();

    @BeforeEach
    void setUp() {
        accessService = new MaintenanceOrderAccessService(authClientPort, repositoryPort);
    }

    @Test
    void hidesSameTenantNonOwnerAsNotFoundWhileMissingTenantRemainsForbidden() {
        MaintenanceOrder order = MaintenanceOrder.create(
                "ORD-1", "resource-1", "ABC-123", "entity-A", "owner-A", null,
                MaintenanceType.CORRECTIVE, OrderPriority.MEDIUM, "Engine issue", null, null);
        when(authClientPort.hasGlobalAccess()).thenReturn(Mono.just(false));
        when(authClientPort.getCurrentEntityId()).thenReturn(Mono.just("entity-A"));
        when(authClientPort.hasEntityWideAccess()).thenReturn(Mono.just(false));
        when(authClientPort.getCurrentUsername()).thenReturn(Mono.just("operator-B"));
        when(repositoryPort.findByIdAndEntityId("order-1", "entity-A")).thenReturn(Mono.just(order));

        StepVerifier.create(accessService.loadAuthorizedOrderForMutation("order-1", new AtomicReference<>()))
                .expectErrorSatisfies(error -> {
                    assertEquals(ConcealedAccessDeniedException.class, error.getClass());
                    DomainException notFound = (DomainException) error;
                    assertEquals(NOT_FOUND_MESSAGE, notFound.getMessage());
                    assertTrue(notFound.isNotFound());
                    StepVerifier.create(exceptionHandler.handleDomain(notFound))
                            .assertNext(response -> assertErrorEnvelope(response, HttpStatus.NOT_FOUND,
                                    "Not Found", NOT_FOUND_MESSAGE))
                            .verifyComplete();
                })
                .verify();

        when(authClientPort.getCurrentEntityId()).thenReturn(Mono.empty());
        StepVerifier.create(accessService.loadAuthorizedOrderForMutation("order-1", new AtomicReference<>()))
                .expectErrorSatisfies(error -> {
                    assertEquals(AccessDeniedException.class, error.getClass());
                    StepVerifier.create(exceptionHandler.handleException((Exception) error, null))
                            .assertNext(response -> assertErrorEnvelope(response, HttpStatus.FORBIDDEN,
                                    "Forbidden", "Access denied: insufficient permissions"))
                            .verifyComplete();
                })
                .verify();

        verify(repositoryPort).findByIdAndEntityId("order-1", "entity-A");
    }

    private void assertErrorEnvelope(
            org.springframework.http.ResponseEntity<ApiResponse<Void>> response,
            HttpStatus status,
            String error,
            String message) {
        assertEquals(status, response.getStatusCode());
        ApiResponse<Void> body = response.getBody();
        assertNotNull(body);
        assertEquals(status.value(), body.status());
        assertEquals(error, body.error());
        assertEquals(message, body.message());
        assertFalse(body.success());
    }
}
