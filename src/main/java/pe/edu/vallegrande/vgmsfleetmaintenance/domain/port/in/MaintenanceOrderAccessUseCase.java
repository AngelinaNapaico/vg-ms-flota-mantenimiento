package pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import reactor.core.publisher.Mono;
import java.util.concurrent.atomic.AtomicReference;

public interface MaintenanceOrderAccessUseCase {
    Mono<Boolean> hasGlobalAccess();
    Mono<String> getCurrentEntityId();
    Mono<String> resolveCurrentActor();
    Mono<String> resolveOptionalOwnerFilter();
    Mono<MaintenanceOrder> verifyReadOwnership(MaintenanceOrder order);
    Mono<MaintenanceOrder> loadAuthorizedOrderForMutation(String id, AtomicReference<String> callerTenantRef);
    Mono<String> resolveEffectiveEntityId(String requestedEntityId);
}
