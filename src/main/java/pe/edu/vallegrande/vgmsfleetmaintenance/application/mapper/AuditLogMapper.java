package pe.edu.vallegrande.vgmsfleetmaintenance.application.mapper;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrderFallbackConstants;
import pe.edu.vallegrande.vgmsfleetmaintenance.application.dto.request.RecordAuditLogRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.application.dto.response.AuditLogResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;

import java.time.Instant;
import java.util.UUID;

/**
 * Application mapper that normalizes and sanitizes audit event inputs
 * into structured application request and response records.
 */
public final class AuditLogMapper {

    private static final String CONFLICT_AUDIT_ERROR_TYPE = "DomainConflictException";

    private AuditLogMapper() {
    }

    public static RecordAuditLogRequest toRequest(
            String action,
            String orderCode,
            String resourceId,
            String actor,
            String tenant,
            String result,
            String correlationId,
            Throwable error) {
        String sanitizedErrorType = error == null
                ? "NONE"
                : error instanceof DomainException domainException && domainException.isConflict()
                        ? CONFLICT_AUDIT_ERROR_TYPE
                        : error.getClass().getSimpleName();
        return new RecordAuditLogRequest(
                action != null && !action.isBlank() ? action : MaintenanceOrderFallbackConstants.UNKNOWN_VALUE,
                orderCode != null && !orderCode.isBlank()
                        ? orderCode
                        : MaintenanceOrderFallbackConstants.NOT_AVAILABLE_VALUE,
                resourceId != null && !resourceId.isBlank()
                        ? resourceId
                        : MaintenanceOrderFallbackConstants.NOT_AVAILABLE_VALUE,
                actor != null && !actor.isBlank() ? actor : MaintenanceOrderFallbackConstants.ANONYMOUS_ACTOR,
                tenant != null && !tenant.isBlank()
                        ? tenant
                        : MaintenanceOrderFallbackConstants.NOT_AVAILABLE_VALUE,
                result != null && !result.isBlank() ? result : MaintenanceOrderFallbackConstants.UNKNOWN_VALUE,
                correlationId != null && !correlationId.isBlank() ? correlationId : UUID.randomUUID().toString(),
                sanitizedErrorType);
    }

    public static AuditLogResponse toResponse(RecordAuditLogRequest request) {
        return new AuditLogResponse(
                Instant.now(),
                request.action(),
                request.orderCode(),
                request.resourceId(),
                request.actor(),
                request.tenant(),
                request.result(),
                request.correlationId(),
                request.errorType());
    }
}
