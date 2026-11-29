package pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageResult;
import reactor.core.publisher.Mono;

import java.util.Collection;

/**
 * Outbound repository port for tenant-scoped persistence and bounded queries of maintenance orders.
 */
public interface MaintenanceOrderRepositoryPort {

    Mono<MaintenanceOrder> findById(String id);

    Mono<MaintenanceOrder> findByIdAndEntityId(String id, String entityId);

    Mono<MaintenanceOrder> findByOrderCodeAndEntityId(String orderCode, String entityId);

    Mono<PageResult<MaintenanceOrder>> findAll(PageRequest pageRequest);

    Mono<PageResult<MaintenanceOrder>> findByEntityId(String entityId, String ownerActor, PageRequest pageRequest);

    Mono<PageResult<MaintenanceOrder>> findByResourceId(String resourceId, PageRequest pageRequest);

    Mono<PageResult<MaintenanceOrder>> findByResourceIdAndEntityId(
            String resourceId, String entityId, String ownerActor, PageRequest pageRequest);

    Mono<PageResult<MaintenanceOrder>> findByOrderStatus(String orderStatus, PageRequest pageRequest);

    Mono<PageResult<MaintenanceOrder>> findByEntityIdAndOrderStatus(
            String entityId, String orderStatus, String ownerActor, PageRequest pageRequest);

    Mono<MaintenanceOrder> save(MaintenanceOrder order);

    Mono<Boolean> existsByResourceIdAndEntityIdAndOrderStatusNotIn(
            String resourceId, String entityId, Collection<String> statuses);
}
