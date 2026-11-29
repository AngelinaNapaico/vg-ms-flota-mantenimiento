package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.ReactiveIndexOperations;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.Arrays;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MaintenanceOrderDatabaseInitializerTest {

    @Test
    void persistenceAdapterDoesNotOwnDatabaseInitialization() {
        Set<String> initializationMethods = Set.of(
                "verifyDatabaseSchemaOnStartup",
                "ensureCollectionWithSchema",
                "ensureAuditIndexes",
                "buildMaintenanceOrdersSchema",
                "buildMaintenanceOrderAuditsSchema",
                "disableTypeDiscriminator");

        assertFalse(Arrays.stream(MaintenanceOrderPersistenceAdapter.class.getDeclaredMethods())
                .anyMatch(method -> initializationMethods.contains(method.getName())));
    }

    @Test
    void initializesExistingCollectionsAndEnsuresAuditIndexes() {
        ReactiveMongoTemplate mongoTemplate = mock(ReactiveMongoTemplate.class);
        ReactiveIndexOperations indexOperations = mock(ReactiveIndexOperations.class);
        when(mongoTemplate.collectionExists(anyString())).thenReturn(Mono.just(true));
        when(mongoTemplate.executeCommand(any(Document.class))).thenReturn(Mono.just(new Document("ok", 1)));
        when(mongoTemplate.indexOps(MaintenanceOrderDatabaseInitializer.MAINTENANCE_ORDER_AUDITS_COLLECTION))
                .thenReturn(indexOperations);
        when(indexOperations.ensureIndex(any(Index.class))).thenReturn(Mono.just("index-name"));
        MaintenanceOrderDatabaseInitializer initializer = new MaintenanceOrderDatabaseInitializer(mongoTemplate);

        StepVerifier.create(initializer.initializeDatabase()).verifyComplete();

        verify(mongoTemplate).collectionExists(MaintenanceOrderDatabaseInitializer.MAINTENANCE_ORDERS_COLLECTION);
        verify(mongoTemplate).collectionExists(MaintenanceOrderDatabaseInitializer.MAINTENANCE_ORDER_AUDITS_COLLECTION);
        verify(mongoTemplate, times(2)).executeCommand(any(Document.class));
        verify(mongoTemplate).indexOps(MaintenanceOrderDatabaseInitializer.MAINTENANCE_ORDER_AUDITS_COLLECTION);
        verify(indexOperations, times(3)).ensureIndex(any(Index.class));
    }
}
