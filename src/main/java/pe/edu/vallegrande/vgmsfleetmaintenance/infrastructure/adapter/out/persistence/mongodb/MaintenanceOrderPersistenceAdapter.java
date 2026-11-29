package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb;

import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.CollectionOptions;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.convert.DefaultMongoTypeMapper;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.schema.MongoJsonSchema;
import org.springframework.data.mongodb.core.validation.Validator;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.vgmsfleetmaintenance.application.usecase.MaintenanceOrderAuditSupport;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.MaintenanceOrderRepositoryPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.OrderValidationLimits;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.WorkshopDetail;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageResult;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document.MaintenanceOrderDocument;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.mapper.MaintenanceOrderDocumentMapper;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.repository.MaintenanceOrderRepository;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.security.TenantScope;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * Outbound MongoDB persistence adapter for maintenance orders.
 * Enforces tenant isolation, user-to-order ownership, optimistic locking,
 * bounded pagination, and MongoDB schema/converter initialization strictly within persistence.
 */
@Slf4j
@Component
public class MaintenanceOrderPersistenceAdapter implements MaintenanceOrderRepositoryPort {

    public static final String MAINTENANCE_ORDERS_COLLECTION = "maintenance_orders";
    public static final String MAINTENANCE_ORDER_AUDITS_COLLECTION = "maintenance_order_audits";
    private static final String CREATED_AT_FIELD = "createdAt";
    private static final String DUPLICATE_KEY_MESSAGE = "A maintenance order with this code or active status already exists";
    private static final String CONCURRENT_UPDATE_MESSAGE = "The maintenance order was updated concurrently. Please retry.";

    private final MaintenanceOrderRepository repository;
    private final ReactiveMongoTemplate mongoTemplate;

    @Autowired
    public MaintenanceOrderPersistenceAdapter(
            MaintenanceOrderRepository repository,
            ReactiveMongoTemplate mongoTemplate) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        disableTypeDiscriminator(mongoTemplate);
    }

    public MaintenanceOrderPersistenceAdapter(MaintenanceOrderRepository repository) {
        this(repository, null);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void verifyDatabaseSchemaOnStartup() {
        if (mongoTemplate == null) {
            return;
        }
        disableTypeDiscriminator(mongoTemplate);
        ensureCollectionWithSchema(MAINTENANCE_ORDERS_COLLECTION, buildMaintenanceOrdersSchema())
                .then(ensureCollectionWithSchema(MAINTENANCE_ORDER_AUDITS_COLLECTION, buildMaintenanceOrderAuditsSchema()))
                .then(ensureAuditIndexes())
                .doOnSuccess(ignored -> log.info("MongoDB collections and strict JSON Schema validators verified"))
                .doOnError(err -> log.warn("MongoDB schema verification deferred [type={}]", err.getClass().getSimpleName()))
                .subscribe(ignored -> { }, err -> { });
    }

    @Override
    public Mono<MaintenanceOrder> findById(String id) {
        return TenantScope.current()
                .flatMap(scope -> repository.findById(id)
                        .filter(doc -> canRead(scope, doc))
                        .map(MaintenanceOrderDocumentMapper::toDomain));
    }

    @Override
    public Mono<MaintenanceOrder> findByIdAndEntityId(String id, String entityId) {
        return TenantScope.current()
                .flatMap(scope -> {
                    if (!scope.canRead(entityId)) {
                        return Mono.empty();
                    }
                    return repository.findByIdAndEntityId(id, entityId)
                            .filter(doc -> canRead(scope, doc))
                            .map(MaintenanceOrderDocumentMapper::toDomain);
                });
    }

    @Override
    public Mono<MaintenanceOrder> findByOrderCodeAndEntityId(String orderCode, String entityId) {
        return TenantScope.current()
                .flatMap(scope -> {
                    if (!scope.canRead(entityId)) {
                        return Mono.empty();
                    }
                    return repository.findByEntityIdAndOrderCode(entityId, orderCode)
                            .filter(doc -> canRead(scope, doc))
                            .map(MaintenanceOrderDocumentMapper::toDomain);
                });
    }

    @Override
    public Mono<PageResult<MaintenanceOrder>> findAll(PageRequest pageRequest) {
        PageRequest effective = normalizePage(pageRequest);
        Pageable pageable = toSpringPageable(effective);
        return TenantScope.current().flatMap(scope -> {
            if (scope.entityId() != null) {
                String owner = scope.hasEntityWideAccess() ? null : scope.actor();
                return queryByEntity(scope, scope.entityId(), owner, effective, pageable);
            }
            if (scope.all()) {
                return buildPageResult(
                        repository.findAllBy(pageable).filter(doc -> canRead(scope, doc)),
                        repository.count(),
                        effective);
            }
            return Mono.just(PageResult.empty(effective));
        });
    }

    @Override
    public Mono<PageResult<MaintenanceOrder>> findByEntityId(
            String entityId, String ownerActor, PageRequest pageRequest) {
        PageRequest effective = normalizePage(pageRequest);
        Pageable pageable = toSpringPageable(effective);
        return TenantScope.current().flatMap(scope -> {
            if (!scope.canRead(entityId)) {
                return Mono.just(PageResult.empty(effective));
            }
            String effectiveOwner = resolveEffectiveOwnerFilter(scope, ownerActor);
            return queryByEntity(scope, entityId, effectiveOwner, effective, pageable);
        });
    }

    @Override
    public Mono<PageResult<MaintenanceOrder>> findByResourceId(String resourceId, PageRequest pageRequest) {
        PageRequest effective = normalizePage(pageRequest);
        Pageable pageable = toSpringPageable(effective);
        return TenantScope.current().flatMap(scope -> {
            if (!scope.all()) {
                return Mono.just(PageResult.empty(effective));
            }
            return buildPageResult(
                    repository.findByResourceId(resourceId, pageable).filter(doc -> canRead(scope, doc)),
                    repository.countByResourceId(resourceId),
                    effective);
        });
    }

    @Override
    public Mono<PageResult<MaintenanceOrder>> findByResourceIdAndEntityId(
            String resourceId, String entityId, String ownerActor, PageRequest pageRequest) {
        PageRequest effective = normalizePage(pageRequest);
        Pageable pageable = toSpringPageable(effective);
        return TenantScope.current().flatMap(scope -> {
            if (!scope.canRead(entityId)) {
                return Mono.just(PageResult.empty(effective));
            }
            String owner = resolveEffectiveOwnerFilter(scope, ownerActor);
            if (owner != null) {
                return buildPageResult(
                        repository.findByEntityIdAndResourceIdAndReportedByDni(entityId, resourceId, owner, pageable),
                        repository.countByEntityIdAndResourceIdAndReportedByDni(entityId, resourceId, owner),
                        effective);
            }
            return buildPageResult(
                    repository.findByEntityIdAndResourceId(entityId, resourceId, pageable),
                    repository.countByEntityIdAndResourceId(entityId, resourceId),
                    effective);
        });
    }

    @Override
    public Mono<PageResult<MaintenanceOrder>> findByOrderStatus(String orderStatus, PageRequest pageRequest) {
        PageRequest effective = normalizePage(pageRequest);
        Pageable pageable = toSpringPageable(effective);
        return TenantScope.current().flatMap(scope -> {
            if (!scope.all()) {
                return Mono.just(PageResult.empty(effective));
            }
            return buildPageResult(
                    repository.findByOrderStatus(orderStatus, pageable).filter(doc -> canRead(scope, doc)),
                    repository.countByOrderStatus(orderStatus),
                    effective);
        });
    }

    @Override
    public Mono<PageResult<MaintenanceOrder>> findByEntityIdAndOrderStatus(
            String entityId, String orderStatus, String ownerActor, PageRequest pageRequest) {
        PageRequest effective = normalizePage(pageRequest);
        Pageable pageable = toSpringPageable(effective);
        return TenantScope.current().flatMap(scope -> {
            if (!scope.canRead(entityId)) {
                return Mono.just(PageResult.empty(effective));
            }
            String owner = resolveEffectiveOwnerFilter(scope, ownerActor);
            if (owner != null) {
                return buildPageResult(
                        repository.findByEntityIdAndOrderStatusAndReportedByDni(entityId, orderStatus, owner, pageable),
                        repository.countByEntityIdAndOrderStatusAndReportedByDni(entityId, orderStatus, owner),
                        effective);
            }
            return buildPageResult(
                    repository.findByEntityIdAndOrderStatus(entityId, orderStatus, pageable),
                    repository.countByEntityIdAndOrderStatus(entityId, orderStatus),
                    effective);
        });
    }

    @Override
    public Mono<MaintenanceOrder> save(MaintenanceOrder order) {
        return TenantScope.current().flatMap(scope -> {
            MaintenanceOrderDocument document = MaintenanceOrderDocumentMapper.toDocument(order);
            return order.getId() != null
                    ? updateExistingDocument(scope, order.getId(), document)
                    : insertNewDocument(scope, document);
        });
    }

    @Override
    public Mono<Boolean> existsByResourceIdAndEntityIdAndOrderStatusNotIn(
            String resourceId, String entityId, Collection<String> statuses) {
        return TenantScope.current().flatMap(scope -> {
            if (!scope.all() && (scope.entityId() == null || !scope.entityId().equals(entityId))) {
                return Mono.error(TenantScope.forbidden());
            }
            return repository.existsByResourceIdAndEntityIdAndOrderStatusNotIn(resourceId, entityId, statuses);
        });
    }

    private Mono<PageResult<MaintenanceOrder>> queryByEntity(
            TenantScope scope, String entityId, String owner, PageRequest effective, Pageable pageable) {
        if (owner != null) {
            return buildPageResult(
                    repository.findByEntityIdAndReportedByDni(entityId, owner, pageable),
                    repository.countByEntityIdAndReportedByDni(entityId, owner),
                    effective);
        }
        return buildPageResult(
                repository.findByEntityId(entityId, pageable).filter(doc -> canRead(scope, doc)),
                repository.countByEntityId(entityId),
                effective);
    }

    private Mono<PageResult<MaintenanceOrder>> buildPageResult(
            Flux<MaintenanceOrderDocument> docsFlux,
            Mono<Long> totalMono,
            PageRequest effective) {
        Mono<List<MaintenanceOrder>> contentMono = (docsFlux != null ? docsFlux : Flux.<MaintenanceOrderDocument>empty())
                .map(MaintenanceOrderDocumentMapper::toDomain)
                .collectList();
        Mono<Long> safeTotalMono = totalMono != null ? totalMono.defaultIfEmpty(0L) : Mono.just(0L);
        return Mono.zip(contentMono, safeTotalMono)
                .map(tuple -> PageResult.of(tuple.getT1(), effective, tuple.getT2()));
    }

    private Mono<MaintenanceOrder> updateExistingDocument(
            TenantScope scope, String id, MaintenanceOrderDocument document) {
        return repository.findById(id)
                .switchIfEmpty(Mono.error(DomainException.notFound("Requested maintenance order was not found")))
                .flatMap(persistedDoc -> {
                    if (!canWrite(scope, persistedDoc)) {
                        return Mono.error(TenantScope.forbidden());
                    }
                    document.setEntityId(persistedDoc.getEntityId());
                    if (document.getCreatedAt() == null) {
                        document.setCreatedAt(persistedDoc.getCreatedAt());
                    }
                    document.setUpdatedAt(Instant.now());
                    return persistWithMappedErrors(document);
                });
    }

    private Mono<MaintenanceOrder> insertNewDocument(TenantScope scope, MaintenanceOrderDocument document) {
        if (!scope.canWrite()) {
            return Mono.error(TenantScope.forbidden());
        }
        if (!scope.all()) {
            if (scope.entityId() == null) {
                return Mono.error(TenantScope.forbidden());
            }
            if (document.getEntityId() != null && !document.getEntityId().equals(scope.entityId())) {
                return Mono.error(TenantScope.forbidden());
            }
            document.setEntityId(scope.entityId());
        }
        Instant now = Instant.now();
        if (document.getCreatedAt() == null) {
            document.setCreatedAt(now);
        }
        document.setUpdatedAt(now);
        return persistWithMappedErrors(document);
    }

    private Mono<MaintenanceOrder> persistWithMappedErrors(MaintenanceOrderDocument document) {
        return repository.save(document)
                .onErrorMap(DuplicateKeyException.class, ex -> new DomainException(DUPLICATE_KEY_MESSAGE, ex))
                .onErrorMap(OptimisticLockingFailureException.class, ex -> new DomainException(CONCURRENT_UPDATE_MESSAGE, ex))
                .map(MaintenanceOrderDocumentMapper::toDomain);
    }

    private String resolveEffectiveOwnerFilter(TenantScope scope, String requestedOwner) {
        if (!scope.hasEntityWideAccess()) {
            return scope.actor();
        }
        return (requestedOwner != null && !requestedOwner.isBlank()) ? requestedOwner : null;
    }

    private PageRequest normalizePage(PageRequest pageRequest) {
        return pageRequest != null ? pageRequest : PageRequest.defaults();
    }

    private Pageable toSpringPageable(PageRequest pageRequest) {
        return org.springframework.data.domain.PageRequest.of(
                pageRequest.page(),
                pageRequest.size(),
                Sort.by(Sort.Direction.DESC, CREATED_AT_FIELD));
    }

    private boolean canRead(TenantScope scope, MaintenanceOrderDocument doc) {
        return scope.canAccessOrder(doc.getEntityId(), doc.getReportedByDni());
    }

    private boolean canWrite(TenantScope scope, MaintenanceOrderDocument doc) {
        return scope.canWrite() && scope.canAccessOrder(doc.getEntityId(), doc.getReportedByDni());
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
                .append("failureReason", requiredStringProp())
                .append("reportedMileage", new Document("bsonType", List.of("int", "long", "null")).append("minimum", 0))
                .append("workshopDetail", new Document("bsonType", List.of("object", "null"))
                        .append("properties", buildWorkshopSchemaProperties()))
                .append("technicalDischargeReport", new Document("bsonType", List.of("object", "null")))
                .append("remarks", nullableStringProp())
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
                        MaintenanceOrderAuditSupport.RESULT_SUCCESS,
                        MaintenanceOrderAuditSupport.RESULT_FAILED)))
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
                .append("initialDiagnosis", nullableStringProp());
    }

    private static Document requiredStringProp() {
        return new Document("bsonType", "string").append("minLength", 1);
    }

    private static Document nullableStringProp() {
        return new Document("bsonType", List.of("string", "null"));
    }

    private static Document decimalCostProp() {
        return new Document("bsonType", List.of("decimal", "null"))
                .append("minimum", 0)
                .append("maximum", WorkshopDetail.MAX_COST.doubleValue());
    }
}
