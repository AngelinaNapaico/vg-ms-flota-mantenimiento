package pe.edu.vallegrande.vgmsfleetmaintenance.application.mapper;

import org.junit.jupiter.api.Test;
import pe.edu.vallegrande.vgmsfleetmaintenance.application.dto.request.RecordAuditLogRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditLogMapperTest {

    @Test
    void usesNamedNotAvailableFallbackForMissingAuditValues() {
        RecordAuditLogRequest request = AuditLogMapper.toRequest(
                "CREATE", null, null, "actor-1", null, "SUCCESS", "correlation-1", null);

        assertEquals("N/A", request.orderCode());
        assertEquals("N/A", request.resourceId());
        assertEquals("N/A", request.tenant());
    }

    @Test
    void preservesConflictDistinctionInAuditWithoutExposingTheErrorMessage() {
        DomainException conflict = DomainException.conflict("active resource conflict details");

        RecordAuditLogRequest request = AuditLogMapper.toRequest(
                "CREATE", "ORD-2026-ABC123", "resource-1", "actor-1", "entity-1", "FAILED", "correlation-1",
                conflict);

        assertTrue(conflict.isConflict());
        assertFalse(conflict.isNotFound());
        assertEquals("DomainConflictException", request.errorType());
        assertFalse(request.errorType().contains(conflict.getMessage()));
    }
}
