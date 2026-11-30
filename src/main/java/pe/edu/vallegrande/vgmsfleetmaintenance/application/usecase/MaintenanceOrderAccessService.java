package pe.edu.vallegrande.vgmsfleetmaintenance.application.usecase;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrderFallbackConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.ConcealedAccessDeniedException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in.MaintenanceOrderAccessUseCase;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.AuthClientPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.MaintenanceOrderRepositoryPort;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Application policy helper enforcing tenant scope and individual user-to-order
 * ownership rules across reads and mutations.
 */
@Component
@RequiredArgsConstructor
public class MaintenanceOrderAccessService implements MaintenanceOrderAccessUseCase {

    private static final String ORDER_NOT_FOUND_MESSAGE = "Requested maintenance order was not found";

    private final AuthClientPort authClientPort;
    private final MaintenanceOrderRepositoryPort repositoryPort;

    public Mono<Boolean> hasGlobalAccess() {
        return authClientPort.hasGlobalAccess().defaultIfEmpty(false);
    }

    public Mono<String> getCurrentEntityId() {
        return authClientPort.getCurrentEntityId().filter(eid -> !eid.isBlank());
    }

    public Mono<String> resolveCurrentActor() {
        return authClientPort.getCurrentUsername().defaultIfEmpty(MaintenanceOrderFallbackConstants.ANONYMOUS_ACTOR);
    }

    public Mono<String> resolveOptionalOwnerFilter() {
        return authClientPort.hasEntityWideAccess()
                .defaultIfEmpty(false)
                .flatMap(hasEntityWide -> Boolean.TRUE.equals(hasEntityWide)
                        ? Mono.just("")
                        : resolveCurrentActor());
    }

    public Mono<MaintenanceOrder> verifyReadOwnership(MaintenanceOrder order) {
        return authClientPort.hasEntityWideAccess()
                .defaultIfEmpty(false)
                .flatMap(hasEntityWide -> {
                    if (Boolean.TRUE.equals(hasEntityWide)) {
                        return Mono.just(order);
                    }
                    return resolveCurrentActor()
                            .filter(actor -> isOwnedByActor(order, actor))
                            .map(actor -> order);
                });
    }

    public Mono<MaintenanceOrder> loadAuthorizedOrderForMutation(
            String id,
            AtomicReference<String> callerTenantRef) {
        return hasGlobalAccess().flatMap(isGlobal -> {
            if (Boolean.TRUE.equals(isGlobal)) {
                return loadGlobalOrderForMutation(id, callerTenantRef);
            }
            return requireAuthenticatedEntityId()
                    .flatMap(callerEntityId -> {
                        callerTenantRef.set(callerEntityId);
                        return repositoryPort.findByIdAndEntityId(id, callerEntityId)
                                .switchIfEmpty(Mono.error(DomainException.notFound(ORDER_NOT_FOUND_MESSAGE)))
                                .flatMap(this::verifyMutationOwnership);
                    });
        });
    }

    public Mono<String> resolveEffectiveEntityId(String requestedEntityId) {
        return hasGlobalAccess().flatMap(isGlobal -> authClientPort.getCurrentEntityId()
                .defaultIfEmpty("")
                .flatMap(callerEntityId -> evaluateEffectiveTenant(isGlobal, callerEntityId, requestedEntityId)));
    }

    public boolean isOwnedByActor(MaintenanceOrder order, String actor) {
        if (order == null || actor == null || actor.isBlank() || MaintenanceOrderFallbackConstants.ANONYMOUS_ACTOR.equals(actor)) {
            return false;
        }
        String owner = order.getReportedByDni();
        return owner != null && actor.equals(owner.trim());
    }

    private Mono<MaintenanceOrder> loadGlobalOrderForMutation(
            String id,
            AtomicReference<String> callerTenantRef) {
        return repositoryPort.findById(id)
                .switchIfEmpty(Mono.error(DomainException.notFound(ORDER_NOT_FOUND_MESSAGE)))
                .flatMap(order -> {
                    if (order.getEntityId() == null || order.getEntityId().isBlank()) {
                        return Mono.error(new DomainException("Persisted maintenance order lacks an owning entity"));
                    }
                    callerTenantRef.set(order.getEntityId());
                    return Mono.just(order);
                });
    }

    private Mono<MaintenanceOrder> verifyMutationOwnership(MaintenanceOrder order) {
        return authClientPort.hasEntityWideAccess()
                .defaultIfEmpty(false)
                .flatMap(hasEntityWide -> {
                    if (Boolean.TRUE.equals(hasEntityWide)) {
                        return Mono.just(order);
                    }
                    return resolveCurrentActor().flatMap(actor -> isOwnedByActor(order, actor)
                            ? Mono.just(order)
                            : Mono.error(new ConcealedAccessDeniedException(ORDER_NOT_FOUND_MESSAGE)));
                });
    }

    private Mono<String> requireAuthenticatedEntityId() {
        return getCurrentEntityId()
                .switchIfEmpty(Mono.error(new AccessDeniedException(
                        "Access denied: authenticated tenant claim is required")));
    }

    private Mono<String> evaluateEffectiveTenant(
            boolean isGlobal,
            String callerEntityId,
            String requestedEntityId) {
        String normalizedCaller = callerEntityId.isBlank() ? null : callerEntityId;
        String normalizedRequested = (requestedEntityId != null && !requestedEntityId.isBlank())
                ? requestedEntityId.trim()
                : null;

        if (isGlobal) {
            String effective = normalizedRequested != null ? normalizedRequested : normalizedCaller;
            if (effective == null) {
                return Mono.error(new DomainException("Entity ID is required to create a maintenance order"));
            }
            return Mono.just(effective);
        }
        if (normalizedCaller == null) {
            return Mono.error(new AccessDeniedException(
                    "Access denied: Fleet vehicles are only managed by the owning entity"));
        }
        if (normalizedRequested != null && !normalizedRequested.equals(normalizedCaller)) {
            return Mono.error(new AccessDeniedException(
                    "Access denied: Fleet vehicles are only managed by the owning entity"));
        }
        return Mono.just(normalizedCaller);
    }
}
