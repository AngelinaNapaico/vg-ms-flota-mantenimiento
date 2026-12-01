package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.MaintenanceOrderRepositoryPort;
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

    private static final String CREATED_AT_FIELD = "createdAt";
    private static final String DUPLICATE_KEY_MESSAGE = "A maintenance order with this code or active status already exists";
    private static final String CONCURRENT_UPDATE_MESSAGE = "The maintenance order was updated concurrently. Please retry.";

    private final MaintenanceOrderRepository repository;

    public MaintenanceOrderPersistenceAdapter(MaintenanceOrderRepository repository) {
        this.repository = repository;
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
                        repository.findAllBy(pageable),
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
            if (scope.entityId() != null) {
                return buildPageResult(
                        repository.findByEntityIdAndResourceId(scope.entityId(), resourceId, pageable),
                        repository.countByEntityIdAndResourceId(scope.entityId(), resourceId),
                        effective);
            }
            return buildPageResult(
                    repository.findByResourceId(resourceId, pageable),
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
            if (scope.entityId() != null) {
                return buildPageResult(
                        repository.findByEntityIdAndOrderStatus(scope.entityId(), orderStatus, pageable),
                        repository.countByEntityIdAndOrderStatus(scope.entityId(), orderStatus),
                        effective);
            }
            return buildPageResult(
                    repository.findByOrderStatus(orderStatus, pageable),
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
                repository.findByEntityId(entityId, pageable),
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


}
