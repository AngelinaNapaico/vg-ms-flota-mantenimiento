package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb;

import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document.MaintenanceOrderDocument;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MaintenanceOrderIndexDefinitionTest {

    @Test
    void declaresOnlyTheQueryBackedNonUniqueIndexesAndPreservesTheActiveUniqueIndex() {
        try {
            assertFalse(MaintenanceOrderDocument.class.getDeclaredField("entityId")
                    .isAnnotationPresent(Indexed.class));
        } catch (NoSuchFieldException exception) {
            throw new AssertionError("MaintenanceOrderDocument must declare entityId", exception);
        }

        CompoundIndexes indexes = MaintenanceOrderDocument.class.getAnnotation(CompoundIndexes.class);
        Map<String, CompoundIndex> byName = Arrays.stream(indexes.value())
                .collect(Collectors.toMap(CompoundIndex::name, Function.identity()));

        Map<String, String> expected = Map.of(
                "idx_resource_entity", "{'resourceId': 1, 'entityId': 1}",
                "idx_order_status_entity", "{'orderStatus': 1, 'entityId': 1}",
                "idx_entity_created_at", "{'entityId': 1, 'createdAt': -1}",
                "idx_entity_reported_by_created_at", "{'entityId': 1, 'reportedByDni': 1, 'createdAt': -1}");

        expected.forEach((name, definition) -> {
            CompoundIndex index = byName.get(name);
            assertTrue(index != null, "Missing index annotation " + name);
            assertEquals(definition, index.def());
            assertFalse(index.unique());
            assertTrue(index.def().contains("'entityId': 1"));
        });

        CompoundIndex existingUnique = byName.get("idx_unique_active_resource_order");
        assertTrue(existingUnique != null);
        assertEquals("{'entityId': 1, 'resourceId': 1, 'active': 1}", existingUnique.def());
        assertEquals("{'active': true}", existingUnique.partialFilter());
        assertTrue(existingUnique.unique());
    }
}
