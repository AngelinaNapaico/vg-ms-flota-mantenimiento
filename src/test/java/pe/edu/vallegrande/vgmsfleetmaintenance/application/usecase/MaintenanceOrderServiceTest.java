package pe.edu.vallegrande.vgmsfleetmaintenance.application.usecase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.TechnicalDischargeReport;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.WorkshopDetail;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.AuditLogRepositoryPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.AuthClientPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.MaintenanceOrderRepositoryPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.ResourceClientPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.MaintenanceType;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderStatus;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderUpdateDetails;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageResult;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception.custom.UpstreamServiceException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MaintenanceOrderServiceTest {

    @Mock
    private MaintenanceOrderRepositoryPort repositoryPort;

    @Mock
    private ResourceClientPort resourceClientPort;

    @Mock
    private AuthClientPort authClientPort;

    @Mock
    private AuditLogRepositoryPort auditLogRepositoryPort;

    private MaintenanceOrderService useCase;
    private MaintenanceOrder newOrder;

    @BeforeEach
    void setUp() {
        useCase = new MaintenanceOrderService(
                repositoryPort,
                resourceClientPort,
                new MaintenanceOrderAccessService(authClientPort, repositoryPort),
                new MaintenanceOrderAuditService(auditLogRepositoryPort, authClientPort));

        lenient().when(authClientPort.getCurrentUsername()).thenReturn(Mono.just("test-user"));
        lenient().when(authClientPort.getCurrentEntityId()).thenReturn(Mono.just("ent-policia"));
        lenient().when(authClientPort.hasGlobalAccess()).thenReturn(Mono.just(false));
        lenient().when(authClientPort.hasEntityWideAccess()).thenReturn(Mono.just(false));
        lenient().when(resourceClientPort.validateResourceBelongsToEntity(any(), any(), any()))
                .thenReturn(Mono.empty());
        lenient().when(resourceClientPort.validateResourceBelongsToEntity(any(), any()))
                .thenReturn(Mono.empty());
        lenient().when(resourceClientPort.disableResourceForMaintenance(any(), any()))
                .thenReturn(Mono.empty());
        lenient().when(resourceClientPort.disableResourceForMaintenance(any()))
                .thenReturn(Mono.empty());
        lenient().when(resourceClientPort.enableResourceToAvailable(any(), any()))
                .thenReturn(Mono.empty());
        lenient().when(resourceClientPort.enableResourceToAvailable(any()))
                .thenReturn(Mono.empty());
        lenient().when(auditLogRepositoryPort.recordAudit(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Mono.empty());

        newOrder = MaintenanceOrder.create(
                null,
                "rec-001",
                "POL-100",
                "ent-policia",
                "test-user",
                null,
                MaintenanceType.CORRECTIVE_ACCIDENT,
                OrderPriority.HIGH,
                "Lateral collision during intervention",
                35000,
                null);
    }

    @Test
    @DisplayName("Should create order and trigger resource disabling in vg-ms-recursos via outbound port")
    void shouldCreateOrderSuccessfully() {
        when(repositoryPort.existsByResourceIdAndEntityIdAndOrderStatusNotIn(
                eq("rec-001"), eq("ent-policia"), anyCollection()))
                .thenReturn(Mono.just(false));
        when(repositoryPort.save(any(MaintenanceOrder.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(useCase.create(newOrder, "mock-token"))
                .expectNextMatches(resp -> resp.getResourceId().equals("rec-001")
                        && Boolean.TRUE.equals(resp.getActive())
                        && resp.getOrderStatus() == OrderStatus.REGISTERED
                        && resp.getOrderCode().startsWith("ORD-"))
                .verifyComplete();

        verify(resourceClientPort, times(1)).disableResourceForMaintenance(eq("rec-001"), eq("mock-token"));
        verify(auditLogRepositoryPort, times(1)).recordAudit(
                eq("CREATE"),
                argThat(code -> code != null && code.startsWith("ORD-")),
                eq("rec-001"),
                eq("test-user"),
                eq("ent-policia"),
                eq("SUCCESS"),
                argThat(id -> id != null && !id.isBlank()),
                eq("NONE"));
    }

    @Test
    @DisplayName("Should propagate upstream failure and audit FAILED instead of swallowing resource errors")
    void shouldPropagateUpstreamErrorWithoutSilentlyContinuing() {
        when(repositoryPort.existsByResourceIdAndEntityIdAndOrderStatusNotIn(
                eq("rec-001"), eq("ent-policia"), anyCollection()))
                .thenReturn(Mono.just(false));
        when(resourceClientPort.disableResourceForMaintenance(eq("rec-001"), eq("mock-token")))
                .thenReturn(Mono.error(new UpstreamServiceException(
                        "External resource service is temporarily unavailable",
                        "disable",
                        503,
                        "HTTP_503:ServiceUnavailable")));

        StepVerifier.create(useCase.create(newOrder, "mock-token"))
                .expectError(UpstreamServiceException.class)
                .verify();

        verify(repositoryPort, never()).save(any());
        verify(auditLogRepositoryPort, times(1)).recordAudit(
                eq("CREATE"),
                argThat(code -> code != null && code.startsWith("ORD-")),
                eq("rec-001"),
                eq("test-user"),
                eq("ent-policia"),
                eq("FAILED"),
                anyString(),
                eq("UpstreamServiceException"));
    }

    @Test
    @DisplayName("Should issue technical discharge and restore resource to AVAILABLE via outbound port")
    void shouldIssueTechnicalDischargeSuccessfully() {
        MaintenanceOrder existingOrder = MaintenanceOrder.rehydrate(
                "orden-mongo-001",
                "ORD-2026-TEST",
                "rec-001",
                "POL-100",
                "ent-policia",
                "test-user",
                null,
                MaintenanceType.CORRECTIVE,
                OrderStatus.IN_WORKSHOP,
                OrderPriority.HIGH,
                "Clutch failure",
                35000,
                null,
                null,
                null,
                "A",
                true,
                0L,
                Instant.now(),
                Instant.now());

        when(repositoryPort.findByIdAndEntityId("orden-mongo-001", "ent-policia"))
                .thenReturn(Mono.just(existingOrder));
        when(repositoryPort.save(any(MaintenanceOrder.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        TechnicalDischargeReport dischargeReport = TechnicalDischargeReport.create(
                "Maintenance completed, clutch calibrated",
                "Road brake and clutch test",
                35015,
                Instant.now(),
                "87654321",
                "Conforming",
                "https://res.cloudinary.com/vallegrande/image/upload/v1234/acta-prueba.pdf");

        StepVerifier.create(useCase.issueTechnicalDischarge("orden-mongo-001", dischargeReport, "mock-token"))
                .expectNextMatches(resp -> resp.getOrderStatus() == OrderStatus.COMPLETED
                        && resp.getTechnicalDischargeReport() != null
                        && resp.getTechnicalDischargeReport().getExitMileage() == 35015)
                .verifyComplete();

        verify(resourceClientPort, times(1)).enableResourceToAvailable(eq("rec-001"), eq("mock-token"));
        verify(auditLogRepositoryPort, times(1)).recordAudit(
                eq("TECHNICAL_DISCHARGE"),
                eq("ORD-2026-TEST"),
                eq("rec-001"),
                eq("test-user"),
                eq("ent-policia"),
                eq("SUCCESS"),
                argThat(id -> id != null && !id.isBlank()),
                eq("NONE"));
    }

    @Test
    @DisplayName("Should reject order creation and persist failure audit when non-global operator targets another entity")
    void shouldRejectCreationForForeignEntity() {
        MaintenanceOrder foreignOrder = MaintenanceOrder.create(
                null, "rec-001", "POL-100", "ent-bomberos", "test-user", null,
                MaintenanceType.CORRECTIVE_ACCIDENT, OrderPriority.HIGH, "Failure", 35000, null);

        StepVerifier.create(useCase.create(foreignOrder, "mock-token"))
                .expectError(AccessDeniedException.class)
                .verify();

        verify(repositoryPort, never()).save(any());
        verify(auditLogRepositoryPort, times(1)).recordAudit(
                eq("CREATE"), any(), eq("rec-001"), eq("test-user"), eq("ent-policia"),
                eq("FAILED"), anyString(), eq("AccessDeniedException"));
    }

    @Test
    @DisplayName("Should reject order creation when non-global operator has no entity assigned")
    void shouldRejectCreationWithoutCallerEntity() {
        when(authClientPort.getCurrentEntityId()).thenReturn(Mono.empty());

        StepVerifier.create(useCase.create(newOrder, "mock-token"))
                .expectError(AccessDeniedException.class)
                .verify();

        verify(repositoryPort, never()).save(any());
        verify(auditLogRepositoryPort, times(1)).recordAudit(
                eq("CREATE"), any(), eq("rec-001"), eq("test-user"), eq("ent-policia"),
                eq("FAILED"), anyString(), eq("AccessDeniedException"));
    }

    @Test
    @DisplayName("Should reject mutation when non-global operator lacks tenant claim without fallback")
    void shouldRejectMutationWhenCallerLacksTenantClaim() {
        when(authClientPort.getCurrentEntityId()).thenReturn(Mono.empty());

        OrderUpdateDetails updateDetails = new OrderUpdateDetails(
                "Attempt without tenant claim", null, null, null, null);

        StepVerifier.create(useCase.update("order-001", updateDetails))
                .expectError(AccessDeniedException.class)
                .verify();

        verify(repositoryPort, never()).findById(anyString());
        verify(repositoryPort, never()).findByIdAndEntityId(anyString(), anyString());
        verify(auditLogRepositoryPort, times(1)).recordAudit(
                eq("UPDATE"), eq("order-001"), eq("RESOURCE_UNAVAILABLE"), eq("test-user"),
                eq("N/A"), eq("FAILED"), anyString(), eq("AccessDeniedException"));
    }

    @Test
    @DisplayName("Should propagate error instead of suppressing when failure audit persistence fails")
    void shouldPropagateErrorWhenFailureAuditPersistenceFails() {
        when(repositoryPort.findByIdAndEntityId("missing-id", "ent-policia"))
                .thenReturn(Mono.empty());
        when(auditLogRepositoryPort.recordAudit(
                eq("START_REPAIR"), any(), any(), any(), any(), eq("FAILED"), any(), any()))
                .thenReturn(Mono.error(new RuntimeException("Audit store down")));

        StepVerifier.create(useCase.startRepair("missing-id"))
                .expectErrorMatches(err -> err instanceof DomainException
                        && "Failed to persist durable audit log for operation".equals(err.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("Should allow global admin to create order with explicit entity ID")
    void shouldAllowGlobalAdminWithExplicitEntityId() {
        when(authClientPort.hasGlobalAccess()).thenReturn(Mono.just(true));
        when(authClientPort.getCurrentEntityId()).thenReturn(Mono.empty());
        when(repositoryPort.existsByResourceIdAndEntityIdAndOrderStatusNotIn(
                eq("rec-001"), eq("ent-policia"), anyCollection()))
                .thenReturn(Mono.just(false));
        when(repositoryPort.save(any(MaintenanceOrder.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(useCase.create(newOrder, "mock-token"))
                .expectNextMatches(saved -> "ent-policia".equals(saved.getEntityId()))
                .verifyComplete();
    }

    @Test
    @DisplayName("Should require entity ID when global admin creates order without entity")
    void shouldRequireEntityIdForGlobalAdminWithoutEntity() {
        when(authClientPort.hasGlobalAccess()).thenReturn(Mono.just(true));
        when(authClientPort.getCurrentEntityId()).thenReturn(Mono.empty());

        MaintenanceOrder orderWithoutEntity = MaintenanceOrder.create(
                null, "rec-001", "POL-100", null, "test-user", null,
                MaintenanceType.PREVENTIVE, OrderPriority.LOW, "Check", 1000, null);

        StepVerifier.create(useCase.create(orderWithoutEntity, "mock-token"))
                .expectError(DomainException.class)
                .verify();

        verify(repositoryPort, never()).save(any());
    }

    @Test
    @DisplayName("Should preserve resourceId and entityId when mutation fails after loading order")
    void shouldPreserveResourceAndTenantInFailureAudit() {
        MaintenanceOrder completedOrder = MaintenanceOrder.rehydrate(
                "order-done-1",
                "ORD-2026-DONE",
                "rec-009",
                "POL-900",
                "ent-policia",
                "test-user",
                null,
                MaintenanceType.PREVENTIVE,
                OrderStatus.COMPLETED,
                OrderPriority.LOW,
                "Routine check",
                20000,
                null,
                null,
                null,
                "A",
                false,
                0L,
                Instant.now(),
                Instant.now());

        when(repositoryPort.findByIdAndEntityId("order-done-1", "ent-policia"))
                .thenReturn(Mono.just(completedOrder));

        StepVerifier.create(useCase.cancel("order-done-1", "Duplicate", ""))
                .expectError(DomainException.class)
                .verify();

        verify(auditLogRepositoryPort, times(1)).recordAudit(
                eq("CANCEL"), eq("ORD-2026-DONE"), eq("rec-009"), eq("test-user"),
                eq("ent-policia"), eq("FAILED"), anyString(), eq("DomainException"));
    }

    @Test
    @DisplayName("Should preserve caller tenant and order reference when target order is not found")
    void shouldPreserveCallerTenantWhenOrderNotFound() {
        when(repositoryPort.findByIdAndEntityId("missing-id", "ent-policia"))
                .thenReturn(Mono.empty());

        StepVerifier.create(useCase.startRepair("missing-id"))
                .expectError(DomainException.class)
                .verify();

        verify(auditLogRepositoryPort, times(1)).recordAudit(
                eq("START_REPAIR"), eq("missing-id"), eq("RESOURCE_UNAVAILABLE"), eq("test-user"),
                eq("ent-policia"), eq("FAILED"), anyString(), eq("DomainException"));
    }

    @Test
    @DisplayName("Should fail operation instead of reporting success when durable audit persistence fails")
    void shouldFailOperationWhenMandatorySuccessAuditFails() {
        when(repositoryPort.existsByResourceIdAndEntityIdAndOrderStatusNotIn(
                eq("rec-001"), eq("ent-policia"), anyCollection()))
                .thenReturn(Mono.just(false));
        when(repositoryPort.save(any(MaintenanceOrder.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(auditLogRepositoryPort.recordAudit(
                eq("CREATE"), any(), any(), any(), any(), eq("SUCCESS"), any(), any()))
                .thenReturn(Mono.error(new RuntimeException("Audit store unavailable")));

        StepVerifier.create(useCase.create(newOrder, "mock-token"))
                .expectError(DomainException.class)
                .verify();
    }

    @Test
    @DisplayName("Should scope all bounded read operations to authenticated tenant and owner")
    void shouldScopeAllReadsToAuthenticatedTenant() {
        MaintenanceOrder ownedOrder = MaintenanceOrder.rehydrate(
                "order-own-1",
                "ORD-2026-OWN001",
                "rec-001",
                "POL-100",
                "ent-policia",
                "test-user",
                null,
                MaintenanceType.CORRECTIVE_ACCIDENT,
                OrderStatus.REGISTERED,
                OrderPriority.HIGH,
                "Failure",
                35000,
                null,
                null,
                null,
                "A",
                true,
                0L,
                Instant.now(),
                Instant.now());

        PageRequest page = PageRequest.defaults();
        PageResult<MaintenanceOrder> singlePage = PageResult.of(List.of(ownedOrder), page, 1L);

        when(repositoryPort.findByEntityId("ent-policia", "test-user", page)).thenReturn(Mono.just(singlePage));
        when(repositoryPort.findByIdAndEntityId("order-own-1", "ent-policia")).thenReturn(Mono.just(ownedOrder));
        when(repositoryPort.findByIdAndEntityId("order-foreign-2", "ent-policia")).thenReturn(Mono.empty());
        when(repositoryPort.findByOrderCodeAndEntityId("ORD-2026-OWN001", "ent-policia"))
                .thenReturn(Mono.just(ownedOrder));
        when(repositoryPort.findByResourceIdAndEntityId("rec-001", "ent-policia", "test-user", page))
                .thenReturn(Mono.just(singlePage));
        when(repositoryPort.findByEntityIdAndOrderStatus("ent-policia", "REGISTERED", "test-user", page))
                .thenReturn(Mono.just(singlePage));

        StepVerifier.create(useCase.findAll(page))
                .expectNextMatches(res -> res.content().size() == 1
                        && "order-own-1".equals(res.content().get(0).getId()))
                .verifyComplete();

        StepVerifier.create(useCase.findById("order-own-1"))
                .expectNextMatches(order -> "ent-policia".equals(order.getEntityId()))
                .verifyComplete();

        StepVerifier.create(useCase.findById("order-foreign-2"))
                .expectErrorMatches(err -> err instanceof DomainException de && de.isNotFound())
                .verify();

        StepVerifier.create(useCase.findByCode("ORD-2026-OWN001", null))
                .expectNextMatches(order -> "ORD-2026-OWN001".equals(order.getOrderCode()))
                .verifyComplete();

        StepVerifier.create(useCase.findByResource("rec-001", page))
                .expectNextMatches(res -> res.content().size() == 1)
                .verifyComplete();

        StepVerifier.create(useCase.findByEntity("ent-bomberos", page))
                .expectNextMatches(res -> res.content().isEmpty())
                .verifyComplete();

        StepVerifier.create(useCase.findByStatus(OrderStatus.REGISTERED, page))
                .expectNextMatches(res -> res.content().size() == 1)
                .verifyComplete();

        verify(repositoryPort, never()).findAll(any());
        verify(repositoryPort, never()).findById(anyString());
        verify(repositoryPort, never()).findByResourceId(anyString(), any());
        verify(repositoryPort, never()).findByOrderStatus(anyString(), any());
        verify(repositoryPort, never()).findByEntityId(eq("ent-bomberos"), any(), any());
    }

    @Test
    @DisplayName("Should persist durable audit logs with correlationId across all lifecycle mutations")
    void shouldPersistDurableAuditAcrossAllLifecycleMutations() {
        MaintenanceOrder order = MaintenanceOrder.rehydrate(
                "order-life-1",
                "ORD-2026-LIFE",
                "rec-055",
                "POL-550",
                "ent-policia",
                "test-user",
                null,
                MaintenanceType.CORRECTIVE,
                OrderStatus.REGISTERED,
                OrderPriority.HIGH,
                "Initial brake defect",
                41000,
                null,
                null,
                null,
                "A",
                true,
                0L,
                Instant.now(),
                Instant.now());

        when(repositoryPort.findByIdAndEntityId("order-life-1", "ent-policia"))
                .thenReturn(Mono.just(order));
        when(repositoryPort.save(any(MaintenanceOrder.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        OrderUpdateDetails updateDetails = new OrderUpdateDetails(
                "Updated brake defect details", 41050, OrderPriority.CRITICAL, null, null);
        StepVerifier.create(useCase.update("order-life-1", updateDetails))
                .expectNextCount(1)
                .verifyComplete();

        WorkshopDetail workshop = WorkshopDetail.create(
                "Central Workshop", "20123456789", null, null, null,
                new BigDecimal("450.00"), null, null, null);
        StepVerifier.create(useCase.assignWorkshop("order-life-1", workshop))
                .expectNextMatches(o -> o.getOrderStatus() == OrderStatus.IN_DIAGNOSIS)
                .verifyComplete();

        StepVerifier.create(useCase.startRepair("order-life-1"))
                .expectNextMatches(o -> o.getOrderStatus() == OrderStatus.IN_WORKSHOP)
                .verifyComplete();

        StepVerifier.create(useCase.passToQualityControl("order-life-1"))
                .expectNextMatches(o -> o.getOrderStatus() == OrderStatus.IN_QUALITY_CONTROL)
                .verifyComplete();

        StepVerifier.create(useCase.cancel("order-life-1", "Unit decommissioned", "Audit test"))
                .expectNextMatches(o -> o.getOrderStatus() == OrderStatus.CANCELLED)
                .verifyComplete();

        for (String action : new String[]{"UPDATE", "ASSIGN_WORKSHOP", "START_REPAIR", "QUALITY_CONTROL", "CANCEL"}) {
            verify(auditLogRepositoryPort, times(1)).recordAudit(
                    eq(action), eq("ORD-2026-LIFE"), eq("rec-055"), eq("test-user"),
                    eq("ent-policia"), eq("SUCCESS"), argThat(id -> id != null && !id.isBlank()), eq("NONE"));
        }
    }

    @Test
    @DisplayName("Should deny same-tenant cross-user read and mutation when individual operator does not own the order")
    void shouldDenySameTenantCrossUserAccessForIndividualOperator() {
        MaintenanceOrder otherUsersOrder = MaintenanceOrder.rehydrate(
                "order-other-user",
                "ORD-2026-OTHER",
                "rec-777",
                "POL-777",
                "ent-policia",
                "another-operator",
                null,
                MaintenanceType.CORRECTIVE,
                OrderStatus.REGISTERED,
                OrderPriority.MEDIUM,
                "Alternator failure",
                28000,
                null,
                null,
                null,
                "A",
                true,
                0L,
                Instant.now(),
                Instant.now());

        PageRequest page = PageRequest.defaults();
        when(repositoryPort.findByIdAndEntityId("order-other-user", "ent-policia"))
                .thenReturn(Mono.just(otherUsersOrder));
        when(repositoryPort.findByEntityId("ent-policia", "test-user", page))
                .thenReturn(Mono.just(PageResult.of(List.of(newOrder), page, 1L)));

        StepVerifier.create(useCase.findAll(page))
                .expectNextMatches(res -> res.content().size() == 1
                        && "test-user".equals(res.content().get(0).getReportedByDni()))
                .verifyComplete();

        StepVerifier.create(useCase.findById("order-other-user"))
                .expectErrorMatches(err -> err instanceof DomainException de && de.isNotFound())
                .verify();

        OrderUpdateDetails updateDetails = new OrderUpdateDetails(
                null, null, null, "Unauthorized edit of colleague order", null);

        StepVerifier.create(useCase.update("order-other-user", updateDetails))
                .expectErrorMatches(err -> err instanceof DomainException de && de.isNotFound())
                .verify();

        verify(repositoryPort, never()).save(any());
        verify(auditLogRepositoryPort, times(1)).recordAudit(
                eq("UPDATE"), eq("order-other-user"), eq("RESOURCE_UNAVAILABLE"), eq("test-user"),
                eq("ent-policia"), eq("FAILED"), argThat(id -> id != null && !id.isBlank()),
                eq("ConcealedAccessDeniedException"));
    }

    @Test
    @DisplayName("Should allow entity-wide administrator to read and mutate same-entity orders owned by other users")
    void shouldAllowEntityWideAdminToManageSameEntityOrders() {
        when(authClientPort.hasEntityWideAccess()).thenReturn(Mono.just(true));

        MaintenanceOrder otherUsersOrder = MaintenanceOrder.rehydrate(
                "order-entity-admin",
                "ORD-2026-ADMIN",
                "rec-888",
                "POL-888",
                "ent-policia",
                "another-operator",
                null,
                MaintenanceType.PREVENTIVE,
                OrderStatus.REGISTERED,
                OrderPriority.LOW,
                "Scheduled check",
                15000,
                null,
                null,
                null,
                "A",
                true,
                0L,
                Instant.now(),
                Instant.now());

        when(repositoryPort.findByIdAndEntityId("order-entity-admin", "ent-policia"))
                .thenReturn(Mono.just(otherUsersOrder));
        when(repositoryPort.save(any(MaintenanceOrder.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(useCase.findById("order-entity-admin"))
                .expectNextMatches(order -> "ORD-2026-ADMIN".equals(order.getOrderCode()))
                .verifyComplete();

        StepVerifier.create(useCase.update("order-entity-admin",
                        new OrderUpdateDetails(null, null, null, "Approved by entity admin", null)))
                .expectNextMatches(order -> "Approved by entity admin".equals(order.getRemarks()))
                .verifyComplete();
    }
}
