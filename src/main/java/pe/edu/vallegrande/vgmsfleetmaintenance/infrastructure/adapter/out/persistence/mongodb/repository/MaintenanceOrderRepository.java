package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import org.springframework.stereotype.Repository;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document.MaintenanceOrderDocument;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collection;

/**
 * Spring Data Reactive MongoDB repository for maintenance orders.
 * Enforces tenant-scoped uniqueness lookups (entityId + orderCode) and bounded
 * Pageable queries.
 */
@Repository
public interface MaintenanceOrderRepository extends ReactiveMongoRepository<MaintenanceOrderDocument, String> {

        Mono<MaintenanceOrderDocument> findByIdAndEntityId(String id, String entityId);

        Mono<MaintenanceOrderDocument> findByEntityIdAndOrderCode(String entityId, String orderCode);

        Flux<MaintenanceOrderDocument> findAllBy(Pageable pageable);

        Flux<MaintenanceOrderDocument> findByEntityId(String entityId, Pageable pageable);

        Mono<Long> countByEntityId(String entityId);

        Flux<MaintenanceOrderDocument> findByEntityIdAndReportedByDni(String entityId, String reportedByDni,
                        Pageable pageable);

        Mono<Long> countByEntityIdAndReportedByDni(String entityId, String reportedByDni);

        Flux<MaintenanceOrderDocument> findByResourceId(String resourceId, Pageable pageable);

        Mono<Long> countByResourceId(String resourceId);

        Flux<MaintenanceOrderDocument> findByEntityIdAndResourceId(String entityId, String resourceId,
                        Pageable pageable);

        Mono<Long> countByEntityIdAndResourceId(String entityId, String resourceId);

        Flux<MaintenanceOrderDocument> findByEntityIdAndResourceIdAndReportedByDni(
                        String entityId, String resourceId, String reportedByDni, Pageable pageable);

        Mono<Long> countByEntityIdAndResourceIdAndReportedByDni(
                        String entityId, String resourceId, String reportedByDni);

        Flux<MaintenanceOrderDocument> findByOrderStatus(String orderStatus, Pageable pageable);

        Mono<Long> countByOrderStatus(String orderStatus);

        Flux<MaintenanceOrderDocument> findByEntityIdAndOrderStatus(String entityId, String orderStatus,
                        Pageable pageable);

        Mono<Long> countByEntityIdAndOrderStatus(String entityId, String orderStatus);

        Flux<MaintenanceOrderDocument> findByEntityIdAndOrderStatusAndReportedByDni(
                        String entityId, String orderStatus, String reportedByDni, Pageable pageable);

        Mono<Long> countByEntityIdAndOrderStatusAndReportedByDni(
                        String entityId, String orderStatus, String reportedByDni);

        Mono<Boolean> existsByResourceIdAndEntityIdAndOrderStatusNotIn(
                        String resourceId, String entityId, Collection<String> orderStatuses);
}
