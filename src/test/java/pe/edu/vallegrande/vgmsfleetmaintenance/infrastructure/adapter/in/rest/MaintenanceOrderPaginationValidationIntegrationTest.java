package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.reactive.server.WebTestClient;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in.MaintenanceOrderUseCase;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.ResourceClientPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.MaintenanceType;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderStatus;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageResult;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.repository.AuditLogRepository;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.repository.MaintenanceOrderRepository;
import reactor.core.publisher.Mono;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@WithMockUser(roles = "SUPER_ADMIN")
class MaintenanceOrderPaginationValidationIntegrationTest {

    private static final String BASE_PATH = "/api/v1/maintenance-orders";
    private static final List<String> PAGED_ENDPOINTS = List.of(
            BASE_PATH,
            BASE_PATH + "/resources/resource-1",
            BASE_PATH + "/entities/entity-1",
            BASE_PATH + "/statuses/REGISTERED");

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private MaintenanceOrderUseCase useCase;

    @MockBean
    private MaintenanceOrderRepository repository;

    @MockBean
    private AuditLogRepository auditLogRepository;

    @MockBean
    private ResourceClientPort resourceClientPort;

    @MockBean
    private ReactiveMongoTemplate mongoTemplate;

    @BeforeEach
    void configurePagedUseCases() {
        when(useCase.findAll(any(PageRequest.class))).thenReturn(Mono.just(PageResult.empty(PageRequest.defaults())));
        when(useCase.findByResource(anyString(), any(PageRequest.class)))
                .thenReturn(Mono.just(PageResult.empty(PageRequest.defaults())));
        when(useCase.findByEntity(anyString(), any(PageRequest.class)))
                .thenReturn(Mono.just(PageResult.empty(PageRequest.defaults())));
        when(useCase.findByStatus(any(OrderStatus.class), any(PageRequest.class)))
                .thenReturn(Mono.just(PageResult.empty(PageRequest.defaults())));
    }

    @Test
    void rejectsNegativePageAndOutOfRangeSizeForEveryPagedEndpoint() {
        for (String endpoint : PAGED_ENDPOINTS) {
            assertValidationError(endpoint + "?page=-1&size=20");
            assertValidationError(endpoint + "?page=0&size=101");
        }
    }

    @Test
    void acceptsPaginationBoundsAcrossAllPagedEndpoints() {
        for (String endpoint : PAGED_ENDPOINTS) {
            webTestClient.get().uri(endpoint + "?page=0&size=100")
                    .exchange()
                    .expectStatus().isEqualTo(HttpStatus.OK);
        }
    }

    @Test
    void validatesPathVariablesAndStillAllowsAValidOrderId() {
        assertValidationError(BASE_PATH + "/" + "x".repeat(51));

        MaintenanceOrder order = MaintenanceOrder.create(
                null, "resource-1", "ABC-123", "entity-1", "12345678", null,
                MaintenanceType.CORRECTIVE, OrderPriority.MEDIUM, "Engine issue", null, null);
        when(useCase.findById("order-001")).thenReturn(Mono.just(order));

        webTestClient.get().uri(BASE_PATH + "/order-001")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.OK);
        verify(useCase).findById("order-001");
    }

    private void assertValidationError(String uri) {
        webTestClient.get().uri(uri)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)
                .expectBody()
                .jsonPath("$.status").isEqualTo(422)
                .jsonPath("$.error").isEqualTo("Unprocessable Entity")
                .jsonPath("$.errors").exists();
    }
}
