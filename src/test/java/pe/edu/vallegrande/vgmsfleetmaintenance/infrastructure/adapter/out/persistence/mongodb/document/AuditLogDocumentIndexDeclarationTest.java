package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document;

import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.index.Indexed;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;

class AuditLogDocumentIndexDeclarationTest {

    @Test
    void reliesOnTheNamedAuditIndexInitializerInsteadOfFieldIndexAnnotations() {
        assertFalse(Arrays.stream(AuditLogDocument.class.getDeclaredFields())
                .anyMatch(field -> field.isAnnotationPresent(Indexed.class)));
    }
}
