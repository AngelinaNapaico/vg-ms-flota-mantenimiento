package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.reactive.server.WebTestClient;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.ResourceClientPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.repository.AuditLogRepository;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.repository.MaintenanceOrderRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class RequestFormatIntegrationTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private MaintenanceOrderRepository repository;

    @MockBean
    private AuditLogRepository auditLogRepository;

    @MockBean
    private ResourceClientPort resourceClientPort;

    @MockBean
    private ReactiveMongoTemplate mongoTemplate;

    @Test
    @WithMockUser(roles = "OPERADOR_ENTIDAD")
    void returns422EnvelopeForNonNumericPageParameter() {
        webTestClient.get().uri("/api/v1/maintenance-orders?page=abc")
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.status").isEqualTo(422)
                .jsonPath("$.error").isEqualTo("Unprocessable Entity")
                .jsonPath("$.message").isEqualTo("Validation constraints failed")
                .jsonPath("$.errors.page").exists();
    }

    @Test
    @WithMockUser(roles = "OPERADOR_ENTIDAD")
    void returns422EnvelopeForUnknownOrderStatus() {
        webTestClient.get().uri("/api/v1/maintenance-orders/statuses/NOT_A_STATUS")
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.status").isEqualTo(422)
                .jsonPath("$.errors.status").exists();
    }

    @Test
    @WithMockUser(roles = "OPERADOR_ENTIDAD")
    void returns422EnvelopeForMalformedPathIdentifier() {
        webTestClient.get().uri("/api/v1/maintenance-orders/invalid!")
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.status").isEqualTo(422)
                .jsonPath("$.errors.id").exists();
    }

    @Test
    @WithMockUser(roles = "OPERADOR_ENTIDAD")
    void returns422EnvelopeWhenRequiredRequestBodyIsMissing() {
        webTestClient.post().uri("/api/v1/maintenance-orders")
                .contentType(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.status").isEqualTo(422)
                .jsonPath("$.error").isEqualTo("Unprocessable Entity")
                .jsonPath("$.errors").exists();
    }

    @Test
    @WithMockUser(roles = "OPERADOR_ENTIDAD")
    void keeps400ForJsonSyntaxThatCannotBeParsed() {
        webTestClient.post().uri("/api/v1/maintenance-orders")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.error").isEqualTo("Bad Request");
    }
}
