package pe.edu.vallegrande.vgmsfleetmaintenance.application.usecase;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainConflictException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.TechnicalDischargeReport;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.WorkshopDetail;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in.MaintenanceOrderUseCase;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in.MaintenanceOrderAccessUseCase;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in.MaintenanceOrderAuditUseCase;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.AuditLogRepositoryPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.AuthClientPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.MaintenanceOrderRepositoryPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.ResourceClientPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderStatus;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderUpdateDetails;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageResult;
import reactor.core.publisher.Mono;

import java.time.Year;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Use case orchestrator for fleet maintenance orders.
 * Delegates authorization policy to MaintenanceOrderAccessService and durable
 * audit recording to MaintenanceOrderAuditService.
 */
@Slf4j
@Service
public class MaintenanceOrderService implements MaintenanceOrderUseCase {

    private static final int ORDER_CODE_SUFFIX_LENGTH = 6;
    private static final String ORDER_NOT_FOUND_MESSAGE = "Requested maintenance order was not found";

    private static final List<String> TERMINAL_STATUSES = List.of(
            OrderStatus.COMPLETED.name(),
            OrderStatus.CANCELLED.name(),
            OrderStatus.COMPLETED.getExternalCode(),
            OrderStatus.CANCELLED.getExternalCode());

    private final MaintenanceOrderRepositoryPort repositoryPort;
    private final ResourceClientPort resourceClientPort;
    private final MaintenanceOrderAccessUseCase accessSupport;
    private final MaintenanceOrderAuditUseCase auditSupport;

    @Autowired
    public MaintenanceOrderService(
            MaintenanceOrderRepositoryPort repositoryPort,
            ResourceClientPort resourceClientPort,
            MaintenanceOrderAccessUseCase accessSupport,
            MaintenanceOrderAuditUseCase auditSupport) {
        this.repositoryPort = repositoryPort;
        this.resourceClientPort = resourceClientPort;
        this.accessSupport = accessSupport;
        this.auditSupport = auditSupport;
    }

    public MaintenanceOrderService(
            MaintenanceOrderRepositoryPort repositoryPort,
            ResourceClientPort resourceClientPort,
            AuthClientPort authClientPort,
            AuditLogRepositoryPort auditLogRepositoryPort) {
        this(
                repositoryPort,
                resourceClientPort,
                new MaintenanceOrderAccessService(authClientPort, repositoryPort),
                new MaintenanceOrderAuditService(auditLogRepositoryPort, authClientPort));
    }

    @Override
    public Mono<PageResult<MaintenanceOrder>> findAll(PageRequest pageRequest) {
        PageRequest effectivePage = pageRequest != null ? pageRequest : PageRequest.defaults();
        return accessSupport.hasGlobalAccess().flatMap(isGlobal -> {
            if (Boolean.TRUE.equals(isGlobal)) {
                return repositoryPort.findAll(effectivePage);
            }
            return accessSupport.getCurrentEntityId()
                    .flatMap(entityId -> accessSupport.resolveOptionalOwnerFilter()
                            .flatMap(owner -> repositoryPort.findByEntityId(
                                    entityId, normalizeOwnerFilter(owner), effectivePage)))
                    .defaultIfEmpty(PageResult.empty(effectivePage));
        });
    }

    @Override
    public Mono<MaintenanceOrder> findById(String id) {
        return accessSupport.hasGlobalAccess()
                .flatMap(isGlobal -> Boolean.TRUE.equals(isGlobal)
                        ? repositoryPort.findById(id)
                        : accessSupport.getCurrentEntityId()
                                .flatMap(entityId -> repositoryPort.findByIdAndEntityId(id, entityId))
                                .flatMap(accessSupport::verifyReadOwnership))
                .switchIfEmpty(Mono.error(DomainException.notFound(ORDER_NOT_FOUND_MESSAGE)));
    }

    @Override
    public Mono<MaintenanceOrder> findByCode(String code, String entityId) {
        return accessSupport.hasGlobalAccess()
                .flatMap(isGlobal -> Boolean.TRUE.equals(isGlobal)
                        ? findByCodeForGlobalAdmin(code, entityId)
                        : accessSupport.getCurrentEntityId()
                                .flatMap(callerEid -> repositoryPort.findByOrderCodeAndEntityId(code, callerEid))
                                .flatMap(accessSupport::verifyReadOwnership))
                .switchIfEmpty(Mono.error(DomainException.notFound(ORDER_NOT_FOUND_MESSAGE)));
    }

    @Override
    public Mono<PageResult<MaintenanceOrder>> findByResource(String resourceId, PageRequest pageRequest) {
        PageRequest effectivePage = pageRequest != null ? pageRequest : PageRequest.defaults();
        return accessSupport.hasGlobalAccess().flatMap(isGlobal -> {
            if (Boolean.TRUE.equals(isGlobal)) {
                return repositoryPort.findByResourceId(resourceId, effectivePage);
            }
            return accessSupport.getCurrentEntityId()
                    .flatMap(entityId -> accessSupport.resolveOptionalOwnerFilter()
                            .flatMap(owner -> repositoryPort.findByResourceIdAndEntityId(
                                    resourceId, entityId, normalizeOwnerFilter(owner), effectivePage)))
                    .defaultIfEmpty(PageResult.empty(effectivePage));
        });
    }

    @Override
    public Mono<PageResult<MaintenanceOrder>> findByEntity(String entityId, PageRequest pageRequest) {
        PageRequest effectivePage = pageRequest != null ? pageRequest : PageRequest.defaults();
        return accessSupport.hasGlobalAccess().flatMap(isGlobal -> {
            if (Boolean.TRUE.equals(isGlobal)) {
                return repositoryPort.findByEntityId(entityId, null, effectivePage);
            }
            return accessSupport.getCurrentEntityId()
                    .filter(callerEid -> callerEid.equals(entityId))
                    .flatMap(callerEid -> accessSupport.resolveOptionalOwnerFilter()
                            .flatMap(owner -> repositoryPort.findByEntityId(
                                    callerEid, normalizeOwnerFilter(owner), effectivePage)))
                    .defaultIfEmpty(PageResult.empty(effectivePage));
        });
    }

    @Override
    public Mono<PageResult<MaintenanceOrder>> findByStatus(OrderStatus status, PageRequest pageRequest) {
        PageRequest effectivePage = pageRequest != null ? pageRequest : PageRequest.defaults();
        return accessSupport.hasGlobalAccess().flatMap(isGlobal -> {
            if (Boolean.TRUE.equals(isGlobal)) {
                return repositoryPort.findByOrderStatus(status.name(), effectivePage);
            }
            return accessSupport.getCurrentEntityId()
                    .flatMap(entityId -> accessSupport.resolveOptionalOwnerFilter()
                            .flatMap(owner -> repositoryPort.findByEntityIdAndOrderStatus(
                                    entityId, status.name(), normalizeOwnerFilter(owner), effectivePage)))
                    .defaultIfEmpty(PageResult.empty(effectivePage));
        });
    }

    @Override
    public Mono<MaintenanceOrder> create(MaintenanceOrder order) {
        return create(order, null);
    }

    @Override
    public Mono<MaintenanceOrder> create(MaintenanceOrder order, String token) {
        log.info("Initiating creation of maintenance order");
        String correlationId = UUID.randomUUID().toString();
        AtomicReference<String> effectiveTenantRef = new AtomicReference<>();

        return accessSupport.resolveCurrentActor().flatMap(actor -> accessSupport
                .resolveEffectiveEntityId(order.getEntityId())
                .flatMap(effectiveTenant -> {
                    effectiveTenantRef.set(effectiveTenant);
                    order.assignTenantScope(effectiveTenant, actor);
                    return validateAndPersistNewOrder(order, effectiveTenant, actor, token, correlationId);
                })
                .onErrorResume(err -> auditSupport.recordCreationFailure(
                        order, effectiveTenantRef.get(), actor, correlationId, err)));
    }

    @Override
    public Mono<MaintenanceOrder> update(String id, OrderUpdateDetails updateDetails) {
        log.info("Updating editable fields for maintenance order");
        return executeStateMutation(id, MaintenanceOrderAuditService.ACTION_UPDATE,
                order -> order.updateDetails(updateDetails));
    }

    @Override
    public Mono<MaintenanceOrder> assignWorkshop(String id, WorkshopDetail workshop) {
        return executeStateMutation(id, MaintenanceOrderAuditService.ACTION_ASSIGN_WORKSHOP,
                order -> order.assignWorkshop(workshop));
    }

    @Override
    public Mono<MaintenanceOrder> startRepair(String id) {
        return executeStateMutation(id, MaintenanceOrderAuditService.ACTION_START_REPAIR,
                MaintenanceOrder::startRepair);
    }

    @Override
    public Mono<MaintenanceOrder> passToQualityControl(String id) {
        return executeStateMutation(id, MaintenanceOrderAuditService.ACTION_QUALITY_CONTROL,
                MaintenanceOrder::passToQualityControl);
    }

    @Override
    public Mono<MaintenanceOrder> issueTechnicalDischarge(String id, TechnicalDischargeReport dischargeReport) {
        return issueTechnicalDischarge(id, dischargeReport, null);
    }

    @Override
    public Mono<MaintenanceOrder> issueTechnicalDischarge(
            String id,
            TechnicalDischargeReport dischargeReport,
            String token) {
        log.info("Issuing technical discharge for maintenance order");
        return executeExternalSyncMutation(
                id,
                MaintenanceOrderAuditService.ACTION_TECHNICAL_DISCHARGE,
                token,
                (order, actor) -> order.issueTechnicalDischarge(dischargeReport, actor));
    }

    @Override
    public Mono<MaintenanceOrder> cancel(String id, String reason, String remarks) {
        return cancel(id, reason, remarks, null);
    }

    @Override
    public Mono<MaintenanceOrder> cancel(String id, String reason, String remarks, String token) {
        log.info("Canceling maintenance order");
        return executeExternalSyncMutation(
                id,
                MaintenanceOrderAuditService.ACTION_CANCEL,
                token,
                (order, actor) -> order.cancel(reason));
    }

    private Mono<MaintenanceOrder> validateAndPersistNewOrder(
            MaintenanceOrder order,
            String effectiveTenant,
            String actor,
            String token,
            String correlationId) {
        return validateResourceOwnership(order.getResourceId(), effectiveTenant, token)
                .then(validateNoActiveOrder(order.getResourceId(), effectiveTenant))
                .then(initializeOrderAndNotifyResource(order, effectiveTenant, actor, token))
                .then(persistNewOrder(order))
                .flatMap(saved -> recordCreationSuccess(saved, actor, correlationId));
    }

    private Mono<Void> validateNoActiveOrder(String resourceId, String effectiveTenant) {
        return repositoryPort.existsByResourceIdAndEntityIdAndOrderStatusNotIn(
                resourceId, effectiveTenant, TERMINAL_STATUSES)
                .flatMap(existsActive -> {
                    if (Boolean.TRUE.equals(existsActive)) {
                        log.warn("Operational resource already has an active maintenance order");
                        return Mono.error(new DomainConflictException(
                                "Operational resource already has an active maintenance order"));
                    }
                    return Mono.empty();
                });
    }

    private Mono<Void> initializeOrderAndNotifyResource(
            MaintenanceOrder order, String effectiveTenant, String actor, String token) {
        order.initializeRegistration(generateOrderCode(), effectiveTenant, actor);
        return notifyResourceDisabled(order.getResourceId(), token);
    }

    private Mono<MaintenanceOrder> persistNewOrder(MaintenanceOrder order) {
        return Mono.defer(() -> repositoryPort.save(order));
    }

    private Mono<MaintenanceOrder> recordCreationSuccess(
            MaintenanceOrder saved, String actor, String correlationId) {
        return auditSupport.recordSuccess(
                MaintenanceOrderAuditService.ACTION_CREATE, saved, actor, correlationId);
    }

    private Mono<MaintenanceOrder> executeStateMutation(
            String id,
            String action,
            Consumer<MaintenanceOrder> mutator) {
        return executeMutation(id, action, false, null, (order, actor) -> mutator.accept(order));
    }

    private Mono<MaintenanceOrder> executeExternalSyncMutation(
            String id,
            String action,
            String token,
            java.util.function.BiConsumer<MaintenanceOrder, String> mutator) {
        return executeMutation(id, action, true, token, mutator);
    }

    private Mono<MaintenanceOrder> executeMutation(
            String id,
            String action,
            boolean notifyExternalResource,
            String token,
            java.util.function.BiConsumer<MaintenanceOrder, String> mutator) {
        String correlationId = UUID.randomUUID().toString();
        AtomicReference<MaintenanceOrder> loadedOrder = new AtomicReference<>();
        AtomicReference<String> callerTenantRef = new AtomicReference<>();

        return accessSupport.resolveCurrentActor().flatMap(actor -> accessSupport
                .loadAuthorizedOrderForMutation(id, callerTenantRef)
                .flatMap(order -> {
                    loadedOrder.set(order);
                    return Mono.<MaintenanceOrder>fromCallable(() -> {
                        mutator.accept(order, actor);
                        return order;
                    }).flatMap(updated -> persistAndAuditMutation(updated, action, actor, correlationId, notifyExternalResource, token));
                })
                .onErrorResume(err -> auditSupport.recordMutationFailure(
                        action, id, loadedOrder.get(), actor, callerTenantRef.get(), correlationId, err)));
    }

    private Mono<MaintenanceOrder> persistAndAuditMutation(
            MaintenanceOrder updated,
            String action,
            String actor,
            String correlationId,
            boolean notifyExternalResource,
            String token) {
        Mono<Void> externalStep = notifyExternalResource
                ? notifyResourceRestored(updated.getResourceId(), token)
                : Mono.when();
        return externalStep
                .then(Mono.defer(() -> repositoryPort.save(updated)))
                .flatMap(saved -> auditSupport.recordSuccess(action, saved, actor, correlationId));
    }

    private Mono<MaintenanceOrder> findByCodeForGlobalAdmin(String code, String requestedEntityId) {
        if (requestedEntityId != null && !requestedEntityId.isBlank()) {
            return repositoryPort.findByOrderCodeAndEntityId(code, requestedEntityId.trim());
        }
        return accessSupport.getCurrentEntityId()
                .flatMap(callerEid -> repositoryPort.findByOrderCodeAndEntityId(code, callerEid))
                .switchIfEmpty(Mono.error(new DomainException(
                        "Entity ID is required to look up a tenant-scoped maintenance order code")));
    }

    private Mono<Void> validateResourceOwnership(String resourceId, String effectiveTenant, String token) {
        return (token != null && !token.isBlank())
                ? resourceClientPort.validateResourceBelongsToEntity(resourceId, effectiveTenant, token)
                : resourceClientPort.validateResourceBelongsToEntity(resourceId, effectiveTenant);
    }

    private Mono<Void> notifyResourceDisabled(String resourceId, String token) {
        return (token != null && !token.isBlank())
                ? resourceClientPort.disableResourceForMaintenance(resourceId, token)
                : resourceClientPort.disableResourceForMaintenance(resourceId);
    }

    private Mono<Void> notifyResourceRestored(String resourceId, String token) {
        return (token != null && !token.isBlank())
                ? resourceClientPort.enableResourceToAvailable(resourceId, token)
                : resourceClientPort.enableResourceToAvailable(resourceId);
    }

    private String generateOrderCode() {
        String year = String.valueOf(Year.now(ZoneOffset.UTC).getValue());
        String suffix = UUID.randomUUID().toString().substring(0, ORDER_CODE_SUFFIX_LENGTH).toUpperCase();
        return "ORD-" + year + "-" + suffix;
    }

    private String normalizeOwnerFilter(String owner) {
        return (owner == null || owner.isBlank()) ? null : owner;
    }
}
