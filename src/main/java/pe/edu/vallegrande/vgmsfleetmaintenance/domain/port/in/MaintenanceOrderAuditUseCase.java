package pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import reactor.core.publisher.Mono;

public interface MaintenanceOrderAuditUseCase {
    Mono<MaintenanceOrder> recordSuccess(String action, MaintenanceOrder savedOrder, String actor, String correlationId);
    Mono<MaintenanceOrder> recordMutationFailure(String action, String orderId, MaintenanceOrder loadedOrder, String actor, String callerTenant, String correlationId, Throwable error);
    Mono<MaintenanceOrder> recordCreationFailure(MaintenanceOrder order, String effectiveTenant, String actor, String correlationId, Throwable error);
    boolean isAuditPersistenceError(Throwable error);
}
