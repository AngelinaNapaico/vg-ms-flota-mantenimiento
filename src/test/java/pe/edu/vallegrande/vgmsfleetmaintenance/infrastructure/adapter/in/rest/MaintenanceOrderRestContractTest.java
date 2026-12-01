package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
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
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageResult;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class MaintenanceOrderRestContractTest {

    private static final String BASE_URI = "/api/v1/maintenance-orders";
    private static final String ORDER_ID = "65f1a2b3c4d5e6f7a8b9c999";
    private static final String RESOURCE_ID = "68ef45d12a8934bc78901234";
    private static final String ENTITY_ID = "65ab12c98d7123ef45678901";
    private static final String ORDER_CODE = "ORD-2026-0001";
    private static final Instant CREATED_AT = Instant.parse("2026-11-20T10:15:30Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-11-21T11:16:31Z");

    private static final Set<String> ENVELOPE_FIELDS = Set.of("timestamp", "status", "success", "message", "data");
    private static final Set<String> PAGE_FIELDS = Set.of("content", "page", "size", "totalElements", "totalPages");
    private static final Set<String> SUMMARY_FIELDS = Set.of(
            "id", "orderCode", "resourceId", "resourcePlate", "entityId", "reportedByDni", "maintenanceType",
            "orderStatus", "priority", "failureReason", "reportedMileage", "createdAt", "updatedAt", "status",
            "codigoOrden", "recursoId", "recursoPlaca", "entidadId", "motivoAveria", "kilometrajeReportado",
            "creadoEn", "actualizadoEn");
    private static final Set<String> DETAIL_FIELDS = Set.of(
            "id", "orderCode", "resourceId", "resourcePlate", "entityId", "reportedByDni", "incidentId",
            "maintenanceType", "orderStatus", "priority", "failureReason", "reportedMileage", "workshopDetail",
            "technicalDischargeReport", "remarks", "status", "createdAt", "updatedAt", "codigoOrden", "recursoId",
            "recursoPlaca", "entidadId", "motivoAveria", "kilometrajeReportado", "observaciones", "creadoEn",
            "actualizadoEn", "detalleTaller", "informeAltaTecnica");
    private static final Set<String> WORKSHOP_FIELDS = Set.of(
            "workshopName", "workshopRuc", "mechanicInCharge", "contactPhone", "workshopAddress", "estimatedCost",
            "finalCost", "estimatedDeliveryDate", "initialDiagnosis");
    private static final Set<String> DISCHARGE_FIELDS = Set.of(
            "technicalVerdict", "testsPerformed", "exitMileage", "dischargeDate", "approvedByDni", "remarks",
            "mediaUrl");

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
    void getAllPreservesPaginatedSummaryJsonContract() {
        when(useCase.findAll(any(PageRequest.class))).thenReturn(Mono.just(pageResult()));

        assertPageResponse(authenticatedClient().get().uri(BASE_URI + "?page=0&size=20").exchange(),
                "Maintenance orders listed");
    }

    @Test
    void getByIdPreservesDetailJsonContract() {
        when(useCase.findById(ORDER_ID)).thenReturn(Mono.just(order()));

        assertDetailResponse(authenticatedClient().get().uri(BASE_URI + "/" + ORDER_ID).exchange(), 200,
                "Maintenance order retrieved");
    }

    @Test
    void getByCodePreservesDetailJsonContract() {
        when(useCase.findByCode(ORDER_CODE, null)).thenReturn(Mono.just(order()));

        assertDetailResponse(authenticatedClient().get().uri(BASE_URI + "/codes/" + ORDER_CODE).exchange(), 200,
                "Maintenance order retrieved");
    }

    @Test
    void getByResourcePreservesPaginatedSummaryJsonContract() {
        when(useCase.findByResource(eq(RESOURCE_ID), any(PageRequest.class))).thenReturn(Mono.just(pageResult()));

        assertPageResponse(authenticatedClient().get()
                .uri(BASE_URI + "/resources/" + RESOURCE_ID + "?page=0&size=20").exchange(),
                "Resource maintenance orders listed");
    }

    @Test
    void getByEntityPreservesPaginatedSummaryJsonContract() {
        when(useCase.findByEntity(eq(ENTITY_ID), any(PageRequest.class))).thenReturn(Mono.just(pageResult()));

        assertPageResponse(authenticatedClient().get()
                .uri(BASE_URI + "/entities/" + ENTITY_ID + "?page=0&size=20").exchange(),
                "Entity maintenance orders listed");
    }

    @Test
    void getByStatusPreservesPaginatedSummaryJsonContract() {
        when(useCase.findByStatus(eq(OrderStatus.REGISTERED), any(PageRequest.class)))
                .thenReturn(Mono.just(pageResult()));

        assertPageResponse(authenticatedClient().get()
                .uri(BASE_URI + "/statuses/REGISTERED?page=0&size=20").exchange(),
                "Status maintenance orders listed");
    }

    @Test
    void createPreservesDetailJsonContractAndCreatedStatus() {
        when(useCase.create(any(MaintenanceOrder.class))).thenReturn(Mono.just(order()));
        String request = """
                {"entityId":"%s","resourceId":"%s","resourcePlate":"POL-102",
                 "maintenanceType":"CORRECTIVE","priority":"HIGH",
                 "failureReason":"Brake pressure loss after patrol","reportedMileage":45200,
                 "remarks":"Vehicle immobilized at central depot"}
                """.formatted(ENTITY_ID, RESOURCE_ID);

        assertDetailResponse(authenticatedClient().post().uri(BASE_URI).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request).exchange(), 201, "Maintenance order created");
    }

    @Test
    void updatePreservesDetailJsonContract() {
        when(useCase.update(eq(ORDER_ID), any(OrderUpdateDetails.class))).thenReturn(Mono.just(order()));

        assertDetailResponse(authenticatedClient().put().uri(BASE_URI + "/" + ORDER_ID)
                .contentType(MediaType.APPLICATION_JSON).bodyValue("{\"remarks\":\"Updated observation\"}")
                .exchange(), 200, "Maintenance order updated");
    }

    @Test
    void assignWorkshopPreservesDetailJsonContract() {
        when(useCase.assignWorkshop(eq(ORDER_ID), any(WorkshopDetail.class))).thenReturn(Mono.just(order()));

        assertDetailResponse(authenticatedClient().patch().uri(BASE_URI + "/" + ORDER_ID + "/assign-workshop")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"workshopName\":\"Taller Central\",\"estimatedCost\":1500.00}")
                .exchange(), 200, "Workshop assigned to maintenance order");
    }

    @Test
    void startRepairPreservesDetailJsonContract() {
        when(useCase.startRepair(ORDER_ID)).thenReturn(Mono.just(order()));

        assertDetailResponse(authenticatedClient().patch().uri(BASE_URI + "/" + ORDER_ID + "/start-repair")
                .exchange(), 200, "Maintenance repair started");
    }

    @Test
    void passToQualityControlPreservesDetailJsonContract() {
        when(useCase.passToQualityControl(ORDER_ID)).thenReturn(Mono.just(order()));

        assertDetailResponse(authenticatedClient().patch().uri(BASE_URI + "/" + ORDER_ID + "/quality-control")
                .exchange(), 200, "Order moved to quality control");
    }

    @Test
    void technicalDischargePreservesDetailJsonContract() {
        when(useCase.issueTechnicalDischarge(eq(ORDER_ID), any(TechnicalDischargeReport.class)))
                .thenReturn(Mono.just(order()));
        String request = """
                {"technicalVerdict":"Vehicle compliant","testsPerformed":"Brake and engine check",
                 "exitMileage":45220,"finalCost":1450.00,"remarks":"Ready for patrol"}
                """;

        assertDetailResponse(authenticatedClient("ENTIDAD_ADMIN").post().uri(BASE_URI + "/" + ORDER_ID + "/technical-discharge")
                .contentType(MediaType.APPLICATION_JSON).bodyValue(request).exchange(), 200,
                "Technical discharge issued");
    }

    @Test
    void cancelPreservesDetailJsonContract() {
        when(useCase.cancel(ORDER_ID, "Reviewed and cleared", "")).thenReturn(Mono.just(order()));

        assertDetailResponse(authenticatedClient("ENTIDAD_ADMIN").patch().uri(BASE_URI + "/" + ORDER_ID + "/cancel")
                .contentType(MediaType.APPLICATION_JSON).bodyValue("{\"reason\":\"Reviewed and cleared\"}")
                .exchange(), 200, "Maintenance order cancelled");
    }

    private WebTestClient authenticatedClient() {
        return authenticatedClient("OPERADOR_ENTIDAD");
    }

    private WebTestClient authenticatedClient(String role) {
        return webTestClient.mutateWith(mockJwt()
                .authorities(new SimpleGrantedAuthority("ROLE_" + role))
                .jwt(jwt -> jwt.subject("user-1").claim("eid", ENTITY_ID)));
    }

    private void assertDetailResponse(WebTestClient.ResponseSpec response, int status, String message) {
        JsonNode root = readResponse(response, status, message);
        JsonNode data = root.get("data");
        assertObjectFields(data, DETAIL_FIELDS);
        for (String field : List.of("id", "orderCode", "resourceId", "resourcePlate", "entityId", "reportedByDni",
                "incidentId", "maintenanceType", "orderStatus", "priority", "failureReason", "status", "createdAt",
                "updatedAt", "codigoOrden", "recursoId", "recursoPlaca", "entidadId", "motivoAveria",
                "observaciones", "creadoEn", "actualizadoEn")) {
            assertTrue(data.get(field).isTextual(), field + " must serialize as a JSON string");
        }
        for (String field : List.of("reportedMileage", "kilometrajeReportado")) {
            assertTrue(data.get(field).isIntegralNumber(), field + " must serialize as a JSON integer");
        }
        assertWorkshop(data.get("workshopDetail"));
        assertEquals(data.get("workshopDetail"), data.get("detalleTaller"));
        assertDischarge(data.get("technicalDischargeReport"));
        assertEquals(data.get("technicalDischargeReport"), data.get("informeAltaTecnica"));
    }

    private void assertPageResponse(WebTestClient.ResponseSpec response, String message) {
        JsonNode root = readResponse(response, 200, message);
        JsonNode page = root.get("data");
        assertObjectFields(page, PAGE_FIELDS);
        assertTrue(page.get("content").isArray());
        assertTrue(page.get("page").isIntegralNumber());
        assertTrue(page.get("size").isIntegralNumber());
        assertTrue(page.get("totalElements").isIntegralNumber());
        assertTrue(page.get("totalPages").isIntegralNumber());
        assertEquals(1, page.get("content").size());
        JsonNode summary = page.get("content").get(0);
        assertObjectFields(summary, SUMMARY_FIELDS);
        for (String field : List.of("id", "orderCode", "resourceId", "resourcePlate", "entityId", "reportedByDni",
                "maintenanceType", "orderStatus", "priority", "failureReason", "createdAt", "updatedAt", "status",
                "codigoOrden", "recursoId", "recursoPlaca", "entidadId", "motivoAveria", "creadoEn",
                "actualizadoEn")) {
            assertTrue(summary.get(field).isTextual(), field + " must serialize as a JSON string");
        }
        assertTrue(summary.get("reportedMileage").isIntegralNumber());
        assertTrue(summary.get("kilometrajeReportado").isIntegralNumber());
    }

    private JsonNode readResponse(WebTestClient.ResponseSpec response, int status, String message) {
        byte[] body = response.expectStatus().isEqualTo(status).expectBody().returnResult().getResponseBody();
        try {
            JsonNode root = objectMapper.readTree(body);
            assertObjectFields(root, ENVELOPE_FIELDS);
            assertTrue(root.get("timestamp").isTextual());
            assertTrue(root.get("status").isIntegralNumber());
            assertEquals(status, root.get("status").intValue());
            assertTrue(root.get("success").isBoolean());
            assertTrue(root.get("success").booleanValue());
            assertTrue(root.get("message").isTextual());
            assertEquals(message, root.get("message").textValue());
            assertTrue(root.get("data").isObject());
            return root;
        } catch (IOException ex) {
            throw new AssertionError("Response was not valid JSON", ex);
        }
    }

    private void assertWorkshop(JsonNode workshop) {
        assertObjectFields(workshop, WORKSHOP_FIELDS);
        for (String field : List.of("workshopName", "workshopRuc", "mechanicInCharge", "contactPhone",
                "workshopAddress", "estimatedDeliveryDate", "initialDiagnosis")) {
            assertTrue(workshop.get(field).isTextual(), field + " must serialize as a JSON string");
        }
        assertTrue(workshop.get("estimatedCost").isNumber());
        assertTrue(workshop.get("finalCost").isNumber());
    }

    private void assertDischarge(JsonNode discharge) {
        assertObjectFields(discharge, DISCHARGE_FIELDS);
        for (String field : List.of("technicalVerdict", "testsPerformed", "dischargeDate", "approvedByDni", "remarks",
                "mediaUrl")) {
            assertTrue(discharge.get(field).isTextual(), field + " must serialize as a JSON string");
        }
        assertTrue(discharge.get("exitMileage").isIntegralNumber());
    }

    private void assertObjectFields(JsonNode node, Set<String> expectedFields) {
        Iterator<String> fieldNames = node.fieldNames();
        Set<String> actualFields = new TreeSet<>();
        fieldNames.forEachRemaining(actualFields::add);
        assertEquals(new TreeSet<>(expectedFields), actualFields);
    }

    private PageResult<MaintenanceOrder> pageResult() {
        return PageResult.of(List.of(order()), new PageRequest(0, 20), 1);
    }

    private MaintenanceOrder order() {
        WorkshopDetail workshop = WorkshopDetail.create(
                "Taller Central", "20123456789", "Mecanico Uno", "987654321", "Av. Central 123",
                new BigDecimal("1500.00"), new BigDecimal("1450.00"), UPDATED_AT.plusSeconds(86400),
                "Brake pads replaced");
        TechnicalDischargeReport discharge = TechnicalDischargeReport.create(
                "Vehicle compliant", "Brake and engine check", 45220, UPDATED_AT, "71234567", "Ready for patrol",
                "https://example.test/discharge.pdf");
        return MaintenanceOrder.rehydrate(
                ORDER_ID, ORDER_CODE, RESOURCE_ID, "POL-102", ENTITY_ID, "71234567", "INC-2026-002",
                MaintenanceType.CORRECTIVE, OrderStatus.COMPLETED, OrderPriority.HIGH,
                "Brake pressure loss after patrol", 45200, workshop, discharge, "Vehicle serviced",
                "I", false, 3L, CREATED_AT, UPDATED_AT);
    }
}
