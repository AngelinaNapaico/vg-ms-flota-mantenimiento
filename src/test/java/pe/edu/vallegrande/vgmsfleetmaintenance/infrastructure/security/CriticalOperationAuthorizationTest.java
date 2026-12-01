package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.reactive.server.WebTestClient;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.TechnicalDischargeReport;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.WorkshopDetail;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in.MaintenanceOrderUseCase;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.MaintenanceType;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderStatus;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderUpdateDetails;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class CriticalOperationAuthorizationTest {

    private static final String BASE_URI = "/api/v1/maintenance-orders";
    private static final String ENTITY_ID = "65ab12c98d7123ef45678901";
    private static final String ORDER_ID = "order-entity-a-001";
    private static final Instant NOW = Instant.parse("2026-11-20T10:15:30Z");
    private static final String CREATE_BODY = """
            {"entityId":"%s","resourceId":"resource-1","resourcePlate":"POL-102",
             "maintenanceType":"CORRECTIVE","priority":"HIGH",
             "failureReason":"Brake pressure loss after patrol","reportedMileage":45200,
             "remarks":"Vehicle immobilized at central depot"}
            """.formatted(ENTITY_ID);
    private static final String WORKSHOP_BODY = """
            {"workshopName":"Taller Central","estimatedCost":1500.00}
            """;
    private static final String DISCHARGE_BODY = """
            {"technicalVerdict":"Vehicle compliant","testsPerformed":"Brake and engine check",
             "exitMileage":45220,"finalCost":1450.00,"remarks":"Ready for patrol"}
            """;
    private static final String CANCEL_BODY = "{\"reason\":\"Reviewed and cleared\"}";

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private MaintenanceOrderUseCase useCase;

    @BeforeEach
    void resetUseCase() {
        reset(useCase);
    }

    @Test
    void operatorCanPerformTheFiveOrdinaryWriteOperationsOnly() {
        stubSuccessfulUseCase();
        WebTestClient operator = clientForRole(RoleConstants.OPERADOR_ENTIDAD);

        for (Mutation mutation : mutations()) {
            int expectedStatus = mutation.critical() ? 403 : mutation.successStatus();
            assertStatus(operator, mutation, expectedStatus);
        }
    }

    @Test
    void administratorsCanPerformAllSevenWriteOperations() {
        stubSuccessfulUseCase();

        for (String role : RoleConstants.CRITICAL_OPERATION_ROLE_NAMES) {
            WebTestClient administrator = clientForRole(role);
            for (Mutation mutation : mutations()) {
                assertStatus(administrator, mutation, mutation.successStatus());
            }
        }
    }

    @Test
    void citizensAndAnalystsCannotPerformWriteOperations() {
        for (String role : List.of(RoleConstants.CIUDADANO, RoleConstants.ANALISTA,
                RoleConstants.ANALISTA_ENTIDAD)) {
            WebTestClient readOnly = clientForRole(role);
            for (Mutation mutation : mutations()) {
                assertStatus(readOnly, mutation, 403);
            }
        }
        verifyNoInteractions(useCase);
    }

    @Test
    void operatorGetsIdenticalForbiddenEnvelopeForProtectedOperationsRegardlessOfOrderId() throws Exception {
        WebTestClient operator = clientForRole(RoleConstants.OPERADOR_ENTIDAD);
        List<JsonNode> responses = List.of(
                forbiddenResponse(operator, HttpMethod.PATCH, BASE_URI + "/" + ORDER_ID + "/cancel", CANCEL_BODY),
                forbiddenResponse(operator, HttpMethod.PATCH, BASE_URI + "/order-entity-b-002/cancel", CANCEL_BODY),
                forbiddenResponse(operator, HttpMethod.PATCH, BASE_URI + "/order-missing-003/cancel", CANCEL_BODY),
                forbiddenResponse(operator, HttpMethod.POST,
                        BASE_URI + "/" + ORDER_ID + "/technical-discharge", DISCHARGE_BODY),
                forbiddenResponse(operator, HttpMethod.POST,
                        BASE_URI + "/order-entity-b-002/technical-discharge", DISCHARGE_BODY),
                forbiddenResponse(operator, HttpMethod.POST,
                        BASE_URI + "/order-missing-003/technical-discharge", DISCHARGE_BODY));

        for (JsonNode response : responses) {
            assertEquals(Set.of("timestamp", "status", "success", "error", "message"), fieldNames(response));
            assertTrue(response.get("timestamp").isTextual());
            assertEquals(403, response.get("status").intValue());
            assertEquals(false, response.get("success").booleanValue());
            assertEquals("Forbidden", response.get("error").textValue());
            assertEquals("Access denied: insufficient permissions", response.get("message").textValue());
        }
        verifyNoInteractions(useCase);
    }

    private void stubSuccessfulUseCase() {
        when(useCase.create(any(MaintenanceOrder.class))).thenReturn(Mono.just(order()));
        when(useCase.update(anyString(), any(OrderUpdateDetails.class))).thenReturn(Mono.just(order()));
        when(useCase.assignWorkshop(anyString(), any(WorkshopDetail.class))).thenReturn(Mono.just(order()));
        when(useCase.startRepair(anyString())).thenReturn(Mono.just(order()));
        when(useCase.passToQualityControl(anyString())).thenReturn(Mono.just(order()));
        when(useCase.issueTechnicalDischarge(anyString(), any(TechnicalDischargeReport.class)))
                .thenReturn(Mono.just(order()));
        when(useCase.cancel(anyString(), anyString(), anyString())).thenReturn(Mono.just(order()));
    }

    private void assertStatus(WebTestClient client, Mutation mutation, int status) {
        WebTestClient.ResponseSpec response = request(client, mutation.method(), mutation.path(), mutation.body());
        response.expectStatus().isEqualTo(status);
    }

    private JsonNode forbiddenResponse(WebTestClient client, HttpMethod method, String path, String body)
            throws Exception {
        byte[] response = request(client, method, path, body)
                .expectStatus().isForbidden()
                .expectBody().returnResult().getResponseBody();
        return objectMapper.readTree(response);
    }

    private WebTestClient.ResponseSpec request(WebTestClient client, HttpMethod method, String path, String body) {
        if (body == null) {
            return client.method(method).uri(path).exchange();
        }
        return client.method(method).uri(path).contentType(MediaType.APPLICATION_JSON).bodyValue(body).exchange();
    }

    private WebTestClient clientForRole(String role) {
        return webTestClient.mutateWith(mockJwt()
                .authorities(new SimpleGrantedAuthority("ROLE_" + role))
                .jwt(jwt -> jwt.subject("actor-1").claim("eid", ENTITY_ID)));
    }

    private List<Mutation> mutations() {
        return List.of(
                new Mutation(HttpMethod.POST, BASE_URI, CREATE_BODY, 201, false),
                new Mutation(HttpMethod.PUT, BASE_URI + "/" + ORDER_ID,
                        "{\"remarks\":\"Updated observation\"}", 200, false),
                new Mutation(HttpMethod.PATCH, BASE_URI + "/" + ORDER_ID + "/assign-workshop",
                        WORKSHOP_BODY, 200, false),
                new Mutation(HttpMethod.PATCH, BASE_URI + "/" + ORDER_ID + "/start-repair", null, 200, false),
                new Mutation(HttpMethod.PATCH, BASE_URI + "/" + ORDER_ID + "/quality-control", null, 200, false),
                new Mutation(HttpMethod.POST, BASE_URI + "/" + ORDER_ID + "/technical-discharge",
                        DISCHARGE_BODY, 200, true),
                new Mutation(HttpMethod.PATCH, BASE_URI + "/" + ORDER_ID + "/cancel", CANCEL_BODY, 200, true));
    }

    private Set<String> fieldNames(JsonNode node) {
        java.util.Set<String> names = new java.util.HashSet<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }

    private MaintenanceOrder order() {
        WorkshopDetail workshop = WorkshopDetail.create(
                "Taller Central", "20123456789", "Mecanico Uno", "987654321", "Av. Central 123",
                new BigDecimal("1500.00"), new BigDecimal("1450.00"), NOW.plusSeconds(86400),
                "Brake pads replaced");
        TechnicalDischargeReport discharge = TechnicalDischargeReport.create(
                "Vehicle compliant", "Brake and engine check", 45220, NOW, "71234567", "Ready for patrol",
                "https://example.test/discharge.pdf");
        return MaintenanceOrder.rehydrate(
                ORDER_ID, "ORD-2026-0001", "resource-1", "POL-102", ENTITY_ID, "71234567", "INC-2026-002",
                MaintenanceType.CORRECTIVE, OrderStatus.COMPLETED, OrderPriority.HIGH,
                "Brake pressure loss after patrol", 45200, workshop, discharge, "Vehicle serviced",
                "I", false, 3L, NOW, NOW.plusSeconds(60));
    }

    private record Mutation(HttpMethod method, String path, String body, int successStatus, boolean critical) {
    }
}
