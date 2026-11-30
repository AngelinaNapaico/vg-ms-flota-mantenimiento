package pe.edu.vallegrande.vgmsfleetmaintenance.application.usecase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.vgmsfleetmaintenance.application.dto.request.RecordAuditLogRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.application.dto.response.AuditLogResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.application.mapper.AuditLogMapper;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in.MaintenanceOrderAuditUseCase;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.AuditLogRepositoryPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.AuthClientPort;
import reactor.core.publisher.Mono;

import java.util.Objects;

/**
 * Application support component encapsulating mandatory durable audit persistence
 * for both successful and failed fleet maintenance operations.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MaintenanceOrderAuditService implements MaintenanceOrderAuditUseCase {

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_ASSIGN_WORKSHOP = "ASSIGN_WORKSHOP";
    public static final String ACTION_START_REPAIR = "START_REPAIR";
    public static final String ACTION_QUALITY_CONTROL = "QUALITY_CONTROL";
    public static final String ACTION_TECHNICAL_DISCHARGE = "TECHNICAL_DISCHARGE";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String AUDIT_PERSISTENCE_FAILURE_MESSAGE = "Failed to persist durable audit log for operation";
    public static final String RESOURCE_UNAVAILABLE_REF = "RESOURCE_UNAVAILABLE";
    public static final String RESULT_SUCCESS = "SUCCESS";
    public static final String RESULT_FAILED = "FAILED";

    private final AuditLogRepositoryPort auditLogRepositoryPort;
    private final AuthClientPort authClientPort;

    public Mono<MaintenanceOrder> recordSuccess(
            String action,
            MaintenanceOrder savedOrder,
            String actor,
            String correlationId) {
        return persistAudit(
                action,
                savedOrder.getOrderCode(),
                savedOrder.getResourceId(),
                actor,
                savedOrder.getEntityId(),
                RESULT_SUCCESS,
                correlationId,
                null)
                .thenReturn(savedOrder);
    }

    public Mono<MaintenanceOrder> recordMutationFailure(
            String action,
            String orderId,
            MaintenanceOrder loadedOrder,
            String actor,
            String callerTenant,
            String correlationId,
            Throwable error) {
        if (isAuditPersistenceError(error)) {
            return Mono.error(error);
        }
        String orderRef = (loadedOrder != null && loadedOrder.getOrderCode() != null)
                ? loadedOrder.getOrderCode()
                : orderId;
        String resourceRef = (loadedOrder != null && loadedOrder.getResourceId() != null)
                ? loadedOrder.getResourceId()
                : RESOURCE_UNAVAILABLE_REF;
        String tenantRef = (loadedOrder != null && loadedOrder.getEntityId() != null)
                ? loadedOrder.getEntityId()
                : callerTenant;

        return persistAudit(action, orderRef, resourceRef, actor, tenantRef, RESULT_FAILED, correlationId, error)
                .then(Mono.error(error));
    }

    public Mono<MaintenanceOrder> recordCreationFailure(
            MaintenanceOrder order,
            String effectiveTenant,
            String actor,
            String correlationId,
            Throwable error) {
        if (isAuditPersistenceError(error)) {
            return Mono.error(error);
        }
        return authClientPort.getCurrentEntityId()
                .filter(eid -> !eid.isBlank())
                .defaultIfEmpty("")
                .flatMap(callerEid -> {
                    String resolvedTenant = effectiveTenant != null
                            ? effectiveTenant
                            : (!callerEid.isBlank() ? callerEid : order.getEntityId());
                    return persistAudit(
                            ACTION_CREATE,
                            order.getOrderCode(),
                            order.getResourceId(),
                            actor,
                            resolvedTenant,
                            RESULT_FAILED,
                            correlationId,
                            error)
                            .then(Mono.error(error));
                });
    }

    public boolean isAuditPersistenceError(Throwable error) {
        return error instanceof DomainException
                && AUDIT_PERSISTENCE_FAILURE_MESSAGE.equals(error.getMessage());
    }

    private Mono<Void> persistAudit(
            String action,
            String orderCode,
            String resourceId,
            String actor,
            String tenant,
            String result,
            String correlationId,
            Throwable error) {
        RecordAuditLogRequest auditRequest = AuditLogMapper.toRequest(
                action, orderCode, resourceId, actor, tenant, result, correlationId, error);
        AuditLogResponse auditEntry = AuditLogMapper.toResponse(auditRequest);

        log.info("AUDIT [timestamp={}, action={}, result={}, correlationId={}, error={}]",
                auditEntry.timestamp(),
                auditEntry.action(),
                auditEntry.result(),
                auditEntry.correlationId(),
                auditEntry.errorType());

        return Objects.requireNonNull(auditLogRepositoryPort, "AuditLogRepositoryPort is required")
                .recordAudit(
                        auditEntry.action(),
                        auditEntry.orderCode(),
                        auditEntry.resourceId(),
                        auditEntry.actor(),
                        auditEntry.tenant(),
                        auditEntry.result(),
                        auditEntry.correlationId(),
                        auditEntry.errorType())
                .onErrorMap(auditErr -> {
                    log.error("Failed to persist mandatory durable audit log [action={}, result={}, correlationId={}, type={}]",
                            auditEntry.action(),
                            auditEntry.result(),
                            auditEntry.correlationId(),
                            auditErr.getClass().getSimpleName());
                    return new DomainException(AUDIT_PERSISTENCE_FAILURE_MESSAGE);
                });
    }
}
