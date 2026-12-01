package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb;

import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.CollectionOptions;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.convert.DefaultMongoTypeMapper;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.schema.MongoJsonSchema;
import org.springframework.data.mongodb.core.validation.Validator;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.vgmsfleetmaintenance.application.usecase.MaintenanceOrderAuditService;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.OrderValidationLimits;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.WorkshopDetail;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception.custom.SchemaInitializationException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.MaintenanceOrderSchemaRepositoryPort;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Initializes MongoDB collection validators and audit indexes at application startup.
 */
@Slf4j
@Component
public class MaintenanceOrderSchemaPersistenceAdapter implements MaintenanceOrderSchemaRepositoryPort {

    public static final String MAINTENANCE_ORDERS_COLLECTION = "maintenance_orders";
    public static final String MAINTENANCE_ORDER_AUDITS_COLLECTION = "maintenance_order_audits";

    private final ReactiveMongoTemplate mongoTemplate;

    @Autowired
    public MaintenanceOrderSchemaPersistenceAdapter(ReactiveMongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
        disableTypeDiscriminator(mongoTemplate);
    }

    @EventListener(ApplicationReadyEvent.class)
    public Mono<Void> verifyDatabaseSchemaOnStartup() {
        if (mongoTemplate == null) {
            return Mono.empty();
        }
        disableTypeDiscriminator(mongoTemplate);
        return initializeDatabase()
                .doOnError(err -> log.warn("MongoDB schema verification deferred [type={}]",
                        err.getClass().getSimpleName()))
                .onErrorMap(err -> new SchemaInitializationException());
    }

    public Mono<Void> initializeDatabase() {
        if (mongoTemplate == null) {
            return Mono.empty();
        }
        disableTypeDiscriminator(mongoTemplate);
        return ensureCollectionWithSchema(MAINTENANCE_ORDERS_COLLECTION, buildMaintenanceOrdersSchema())
                .then(ensureCollectionWithSchema(MAINTENANCE_ORDER_AUDITS_COLLECTION,
                        buildMaintenanceOrderAuditsSchema()))
                .then(ensureAuditIndexes())
                .doOnSuccess(ignored -> log.info("MongoDB collections and strict JSON Schema validators verified"));
    }

    private void disableTypeDiscriminator(ReactiveMongoTemplate template) {
        if (template != null && template.getConverter() instanceof MappingMongoConverter converter) {
            converter.setTypeMapper(new DefaultMongoTypeMapper(null));
        }
    }

    private Mono<Void> ensureCollectionWithSchema(String collectionName, Document jsonSchema) {
        Mono<Boolean> existsMono = mongoTemplate.collectionExists(collectionName);
        if (existsMono == null) {
            return Mono.empty();
        }
        return existsMono.flatMap(exists -> {
            if (!Boolean.TRUE.equals(exists)) {
                CollectionOptions options = CollectionOptions.empty()
                        .validator(Validator.schema(MongoJsonSchema.of(jsonSchema)))
                        .strictValidation()
                        .failOnValidationError();
                Mono<?> createMono = mongoTemplate.createCollection(collectionName, options);
                return createMono != null ? createMono.then() : Mono.empty();
            }
            Document collMod = new Document("collMod", collectionName)
                    .append("validator", new Document("$jsonSchema", jsonSchema))
                    .append("validationLevel", "strict")
                    .append("validationAction", "error");
            Mono<Document> cmdMono = mongoTemplate.executeCommand(collMod);
            return cmdMono != null ? cmdMono.then() : Mono.empty();
        });
    }

    private Mono<Void> ensureAuditIndexes() {
        var indexOps = mongoTemplate.indexOps(MAINTENANCE_ORDER_AUDITS_COLLECTION);
        if (indexOps == null) {
            return Mono.empty();
        }
        Mono<String> tsIdx = indexOps.ensureIndex(new Index().on("timestamp", Sort.Direction.DESC).named("idx_audit_timestamp"));
        Mono<String> tenantIdx = indexOps.ensureIndex(new Index().on("tenant", Sort.Direction.ASC).named("idx_audit_tenant"));
        Mono<String> corrIdx = indexOps.ensureIndex(new Index().on("correlationId", Sort.Direction.ASC).named("idx_audit_correlation_id"));
        if (tsIdx == null || tenantIdx == null || corrIdx == null) {
            return Mono.empty();
        }
        return Mono.when(tsIdx, tenantIdx, corrIdx);
    }

    public static Document buildMaintenanceOrdersSchema() {
        Document properties = new Document()
                .append("orderCode", requiredStringProp())
                .append("resourceId", requiredStringProp())
                .append("resourcePlate", requiredStringProp())
                .append("entityId", requiredStringProp())
                .append("reportedByDni", nullableStringProp())
                .append("incidentId", nullableStringProp())
                .append("maintenanceType", requiredStringProp())
                .append("orderStatus", requiredStringProp())
                .append("priority", requiredStringProp())
                .append("failureReason", requiredStringProp(OrderValidationLimits.MAX_DESCRIPTION_LENGTH))
                .append("reportedMileage", new Document("bsonType", List.of("int", "long", "null")).append("minimum", 0))
                .append("workshopDetail", new Document("bsonType", List.of("object", "null"))
                        .append("properties", buildWorkshopSchemaProperties()))
                .append("technicalDischargeReport", new Document("bsonType", List.of("object", "null"))
                        .append("properties", new Document("remarks",
                                nullableStringProp(OrderValidationLimits.MAX_DESCRIPTION_LENGTH))))
                .append("remarks", nullableStringProp(OrderValidationLimits.MAX_CANCELLED_REMARKS_LENGTH))
                .append("status", new Document("bsonType", "string").append("enum", List.of(
                        OrderValidationLimits.ACTIVE_RECORD_STATUS,
                        OrderValidationLimits.INACTIVE_RECORD_STATUS)))
                .append("active", new Document("bsonType", "bool"))
                .append("version", new Document("bsonType", List.of("long", "int", "null")))
                .append("createdAt", new Document("bsonType", "date"))
                .append("updatedAt", new Document("bsonType", "date"));

        return new Document("bsonType", "object")
                .append("required", List.of(
                        "orderCode", "resourceId", "resourcePlate", "entityId",
                        "maintenanceType", "orderStatus", "priority", "failureReason",
                        "status", "active", "createdAt", "updatedAt"))
                .append("properties", properties);
    }

    public static Document buildMaintenanceOrderAuditsSchema() {
        Document properties = new Document()
                .append("timestamp", new Document("bsonType", "date"))
                .append("action", requiredStringProp())
                .append("orderCode", requiredStringProp())
                .append("resourceId", requiredStringProp())
                .append("actor", requiredStringProp())
                .append("tenant", requiredStringProp())
                .append("result", new Document("bsonType", "string").append("enum", List.of(
                        MaintenanceOrderAuditService.RESULT_SUCCESS,
                        MaintenanceOrderAuditService.RESULT_FAILED)))
                .append("correlationId", requiredStringProp())
                .append("errorDetails", nullableStringProp());

        return new Document("bsonType", "object")
                .append("required", List.of(
                        "timestamp", "action", "orderCode", "resourceId",
                        "actor", "tenant", "result", "correlationId"))
                .append("properties", properties);
    }

    private static Document buildWorkshopSchemaProperties() {
        return new Document()
                .append("workshopName", nullableStringProp())
                .append("workshopRuc", nullableStringProp())
                .append("mechanicInCharge", nullableStringProp())
                .append("contactPhone", nullableStringProp())
                .append("workshopAddress", nullableStringProp())
                .append("estimatedCost", decimalCostProp())
                .append("finalCost", decimalCostProp())
                .append("estimatedDeliveryDate", new Document("bsonType", List.of("date", "null")))
                .append("initialDiagnosis", nullableStringProp(OrderValidationLimits.MAX_DESCRIPTION_LENGTH));
    }

    private static Document requiredStringProp() {
        return new Document("bsonType", "string").append("minLength", 1);
    }

    private static Document requiredStringProp(int maxLength) {
        return requiredStringProp().append("maxLength", maxLength);
    }

    private static Document nullableStringProp() {
        return new Document("bsonType", List.of("string", "null"));
    }

    private static Document nullableStringProp(int maxLength) {
        return nullableStringProp().append("maxLength", maxLength);
    }

    private static Document decimalCostProp() {
        return new Document("bsonType", List.of("decimal", "null"))
                .append("minimum", 0)
                .append("maximum", WorkshopDetail.MAX_COST.doubleValue());
    }

}
