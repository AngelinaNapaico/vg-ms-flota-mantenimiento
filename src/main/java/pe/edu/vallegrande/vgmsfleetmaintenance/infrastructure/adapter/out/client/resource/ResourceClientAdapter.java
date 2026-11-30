package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.client.resource;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrderFallbackConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out.ResourceClientPort;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.client.resource.dto.OperationalResourceDTO;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.client.resource.mapper.ResourceClientMapper;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception.custom.UpstreamServiceException;
import reactor.core.publisher.Mono;

/**
 * Outbound WebClient adapter communicating with the external resources
 * microservice.
 * Enforces mandatory Bearer token propagation, validates ownership integrity,
 * logs sanitized diagnostic metadata, and translates upstream failures cleanly.
 */
@Slf4j
@Component
public class ResourceClientAdapter implements ResourceClientPort {

    private static final String RESOURCES_API_BASE_PATH = "/api/v1/resources";
    private static final String AVAILABILITY_UNDER_MAINTENANCE = "UNDER_MAINTENANCE";
    private static final String AVAILABILITY_AVAILABLE = "AVAILABLE";
    private static final int MAX_CAUSE_CHAIN_DEPTH = 5;

    private final WebClient webClient;

    public ResourceClientAdapter(
            WebClient.Builder webClientBuilder,
            @Value("${services.recursos.url}") String resourceServiceUrl) {
        this.webClient = webClientBuilder
                .baseUrl(resourceServiceUrl + RESOURCES_API_BASE_PATH)
                .build();
    }

    @Override
    public Mono<Void> disableResourceForMaintenance(String resourceId) {
        return disableResourceForMaintenance(resourceId, null);
    }

    @Override
    public Mono<Void> enableResourceToAvailable(String resourceId) {
        return enableResourceToAvailable(resourceId, null);
    }

    @Override
    public Mono<Void> validateResourceBelongsToEntity(String resourceId, String entityId) {
        return validateResourceBelongsToEntity(resourceId, entityId, null);
    }

    @Override
    public Mono<Void> validateResourceBelongsToEntity(String resourceId, String entityId, String bearerToken) {
        if (resourceId == null || resourceId.isBlank()) {
            return Mono.error(new DomainException("Resource ID is required for validation"));
        }
        if (entityId == null || entityId.isBlank()) {
            return Mono.error(new DomainException("Entity ID is required for resource validation"));
        }

        return requireBearerToken(bearerToken).flatMap(resolvedToken -> webClient.get()
                .uri(uriBuilder -> uriBuilder.path("/{id}").build(resourceId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + resolvedToken)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, response -> handle4xx(
                        response.statusCode().value(),
                        "validate",
                        "Operational resource not found or access denied in resource service",
                        response.createException()))
                .onStatus(HttpStatusCode::is5xxServerError, response -> handle5xx(
                        response.statusCode().value(),
                        "validate",
                        response.createException()))
                .bodyToMono(OperationalResourceDTO.class)
                .flatMap(raw -> Mono.justOrEmpty(ResourceClientMapper.unwrap(raw)))
                .switchIfEmpty(Mono.error(new DomainException("Operational resource record not found")))
                .flatMap(resource -> verifyResourceTenant(resource, entityId))
                .onErrorMap(
                        e -> !(e instanceof DomainException || e instanceof UpstreamServiceException),
                        err -> mapTransportError("validate", "Failed to verify resource with external service", err))
                .then());
    }

    @Override
    public Mono<Void> disableResourceForMaintenance(String resourceId, String bearerToken) {
        return updateResourceAvailability(resourceId, bearerToken, AVAILABILITY_UNDER_MAINTENANCE, "disable");
    }

    @Override
    public Mono<Void> enableResourceToAvailable(String resourceId, String bearerToken) {
        return updateResourceAvailability(resourceId, bearerToken, AVAILABILITY_AVAILABLE, "enable");
    }

    private Mono<Void> updateResourceAvailability(
            String resourceId,
            String bearerToken,
            String targetAvailability,
            String operation) {
        OperationalResourceDTO payload = ResourceClientMapper.toDTO(resourceId, targetAvailability);
        log.info("Requesting resource availability update [op={}, targetAvailability={}]",
                operation, payload.getAvailability());

        return requireBearerToken(bearerToken).flatMap(resolvedToken -> webClient.patch()
                .uri(uriBuilder -> uriBuilder
                        .path("/{id}/availability")
                        .queryParam("availability", payload.getAvailability())
                        .build(resourceId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + resolvedToken)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, response -> handle4xx(
                        response.statusCode().value(),
                        operation,
                        "External resource service rejected the operation",
                        response.createException()))
                .onStatus(HttpStatusCode::is5xxServerError, response -> handle5xx(
                        response.statusCode().value(),
                        operation,
                        response.createException()))
                .toBodilessEntity()
                .onErrorMap(
                        e -> !(e instanceof DomainException || e instanceof UpstreamServiceException),
                        err -> mapTransportError(operation, "Failed to communicate with external resource service",
                                err))
                .doOnSuccess(entity -> log.info(
                        "Resource availability updated [op={}, targetAvailability={}]",
                        operation, payload.getAvailability()))
                .doOnError(err -> log.warn(
                        "Failed to update availability in resource service [op={}, type={}]",
                        operation, err.getClass().getSimpleName()))
                .then());
    }

    private Mono<Void> verifyResourceTenant(OperationalResourceDTO resource, String expectedEntityId) {
        if (resource.getEntityId() == null || !resource.getEntityId().equals(expectedEntityId)) {
            log.warn("Resource ownership mismatch detected [op=validate]");
            return Mono.error(new DomainException("Operational resource does not belong to the caller entity"));
        }
        return Mono.empty();
    }

    private Mono<Throwable> handle4xx(
            int status,
            String operation,
            String domainMessage,
            Mono<? extends Throwable> exceptionMono) {
        return exceptionMono.flatMap(err -> {
            log.warn("Resource service rejected [op={}, status={}, type={}]",
                    operation, status, err.getClass().getSimpleName());
            return Mono.error(new DomainException(domainMessage));
        });
    }

    private Mono<Throwable> handle5xx(
            int status,
            String operation,
            Mono<? extends Throwable> exceptionMono) {
        return exceptionMono.flatMap(err -> {
            String technicalCause = buildTechnicalCause(status, err);
            log.error("Resource service 5xx failure [op={}, status={}, cause={}]",
                    operation, status, technicalCause);
            return Mono.error(new UpstreamServiceException(
                    "External resource service is temporarily unavailable",
                    operation,
                    status,
                    technicalCause));
        });
    }

    private UpstreamServiceException mapTransportError(String operation, String message, Throwable err) {
        String technicalCause = buildTechnicalCause(null, err);
        log.error("Resource service transport failure [op={}, cause={}]", operation, technicalCause);
        return new UpstreamServiceException(message, operation, null, technicalCause);
    }

    private Mono<String> requireBearerToken(String explicitToken) {
        if (explicitToken != null && !explicitToken.isBlank()) {
            return Mono.just(explicitToken.trim());
        }
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(JwtAuthenticationToken.class::isInstance)
                .cast(JwtAuthenticationToken.class)
                .map(jwt -> jwt.getToken().getTokenValue())
                .filter(token -> token != null && !token.isBlank())
                .switchIfEmpty(Mono.error(new AuthenticationCredentialsNotFoundException(
                        "Authenticated bearer token is required for inter-service communication")));
    }

    private String buildTechnicalCause(Integer status, Throwable err) {
        String rootType = resolveRootCauseType(err);
        return status != null ? "HTTP_" + status + ":" + rootType : "TRANSPORT:" + rootType;
    }

    private String resolveRootCauseType(Throwable err) {
        if (err == null) {
            return MaintenanceOrderFallbackConstants.UNKNOWN_VALUE;
        }
        Throwable cursor = err;
        int depth = 0;
        while (cursor.getCause() != null && cursor.getCause() != cursor && depth < MAX_CAUSE_CHAIN_DEPTH) {
            cursor = cursor.getCause();
            depth++;
        }
        return cursor.getClass().getSimpleName();
    }
}
