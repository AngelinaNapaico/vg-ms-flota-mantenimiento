package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;

class MaintenanceOrderReporterStatusIndexTest {

    @Test
    void declaresIndexForEntityStatusAndReporterPageQuery() {
        CompoundIndexes indexes = MaintenanceOrderDocument.class.getAnnotation(CompoundIndexes.class);
        assertNotNull(indexes);

        CompoundIndex index = java.util.Arrays.stream(indexes.value())
                .filter(candidate -> "idx_entity_status_reporter_created_at".equals(candidate.name()))
                .findFirst()
                .orElseThrow();

        assertEquals("{'entityId': 1, 'orderStatus': 1, 'reportedByDni': 1, 'createdAt': -1}", index.def());
        assertFalse(index.unique());
    }
}
