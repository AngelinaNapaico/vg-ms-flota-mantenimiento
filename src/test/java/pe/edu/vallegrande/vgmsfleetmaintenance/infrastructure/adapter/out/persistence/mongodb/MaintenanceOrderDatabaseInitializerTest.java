package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb;

import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.config.MaintenanceOrderSchemaPersistenceAdapter;

import org.bson.Document;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.ReactiveIndexOperations;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception.custom.SchemaInitializationException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.Arrays;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

@ExtendWith(OutputCaptureExtension.class)
class MaintenanceOrderSchemaPersistenceAdapterTest {

    private static final String FAKE_CONNECTION_STRING = "mongodb://fake-user:fake-password@fake-host:27017/private-db";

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
        when(mongoTemplate.indexOps(MaintenanceOrderSchemaPersistenceAdapter.MAINTENANCE_ORDER_AUDITS_COLLECTION))
                .thenReturn(indexOperations);
        when(indexOperations.ensureIndex(any(Index.class))).thenReturn(Mono.just("index-name"));
        MaintenanceOrderSchemaPersistenceAdapter initializer = new MaintenanceOrderSchemaPersistenceAdapter(mongoTemplate);

        StepVerifier.create(initializer.initializeDatabase()).verifyComplete();

        verify(mongoTemplate).collectionExists(MaintenanceOrderSchemaPersistenceAdapter.MAINTENANCE_ORDERS_COLLECTION);
        verify(mongoTemplate).collectionExists(MaintenanceOrderSchemaPersistenceAdapter.MAINTENANCE_ORDER_AUDITS_COLLECTION);
        verify(mongoTemplate, times(2)).executeCommand(any(Document.class));
        verify(mongoTemplate).indexOps(MaintenanceOrderSchemaPersistenceAdapter.MAINTENANCE_ORDER_AUDITS_COLLECTION);
        verify(indexOperations, times(3)).ensureIndex(any(Index.class));
    }

    @Test
    void failedStartupVerificationUsesSafeExceptionWithoutCause() {
        ReactiveMongoTemplate mongoTemplate = mock(ReactiveMongoTemplate.class);
        when(mongoTemplate.collectionExists(anyString()))
                .thenReturn(Mono.error(new IllegalStateException(FAKE_CONNECTION_STRING)));
        MaintenanceOrderSchemaPersistenceAdapter initializer = new MaintenanceOrderSchemaPersistenceAdapter(mongoTemplate);

        StepVerifier.create(initializer.verifyDatabaseSchemaOnStartup())
                .expectErrorSatisfies(error -> {
                    assertTrue(error instanceof SchemaInitializationException);
                    assertTrue(error.getMessage().equals(
                            SchemaInitializationException.SAFE_MESSAGE));
                    assertNull(error.getCause());
                })
                .verify();
    }

    @Test
    void springEventListenerLogsOnlySafeFailureAndKeepsContextActive(CapturedOutput output) {
        ReactiveMongoTemplate mongoTemplate = mock(ReactiveMongoTemplate.class);
        when(mongoTemplate.collectionExists(anyString()))
                .thenReturn(Mono.error(new IllegalStateException(FAKE_CONNECTION_STRING)));
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(ReactiveMongoTemplate.class, () -> mongoTemplate);
            context.registerBean(MaintenanceOrderSchemaPersistenceAdapter.class,
                    () -> new MaintenanceOrderSchemaPersistenceAdapter(mongoTemplate));
            context.refresh();

            context.publishEvent(new ApplicationReadyEvent(new SpringApplication(), new String[0], context,
                    Duration.ZERO));

            assertTrue(context.isActive());
            assertTrue(output.getAll().contains(
                    "MongoDB schema verification deferred [type=IllegalStateException]"));
            assertTrue(output.getAll().contains(
                    SchemaInitializationException.SAFE_MESSAGE));
            assertFalse(output.getAll().contains(FAKE_CONNECTION_STRING));
        }
    }
}
