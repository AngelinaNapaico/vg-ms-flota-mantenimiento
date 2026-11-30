package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.client.auth.mapper;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrderFallbackConstants;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.client.auth.dto.AuthUserDTO;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.security.RoleConstants;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Mapper converting Spring Security Authentication principals, JWT claims,
 * and granted authorities into a normalized AuthUserDTO.
 */
public final class AuthUserMapper {

    private static final String ROLE_PREFIX = "ROLE_";
    private static final Set<String> ENTITY_WIDE_ROLES = Set.of(
            RoleConstants.SUPER_ADMIN,
            RoleConstants.ADMIN,
            RoleConstants.ENTIDAD_ADMIN,
            RoleConstants.MUNICIPALIDAD_ADMIN,
            RoleConstants.ANALISTA,
            RoleConstants.ANALISTA_ENTIDAD);

    private AuthUserMapper() {
    }

    public static AuthUserDTO fromAuthentication(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return new AuthUserDTO(MaintenanceOrderFallbackConstants.ANONYMOUS_ACTOR, null, false, false);
        }

        Map<String, Object> claims = extractClaims(authentication);
        String username = resolveUsername(claims, authentication);
        String entityId = normalizeClaim(claims.get("eid"));
        Set<String> normalizedRoles = extractNormalizedRoles(authentication);
        boolean globalAccess = normalizedRoles.contains(RoleConstants.SUPER_ADMIN);
        boolean entityWideAccess = globalAccess
                || normalizedRoles.stream().anyMatch(ENTITY_WIDE_ROLES::contains);

        return new AuthUserDTO(username, entityId, globalAccess, entityWideAccess);
    }

    private static Map<String, Object> extractClaims(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwtToken) {
            return jwtToken.getTokenAttributes();
        }
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getClaims();
        }
        return Map.of();
    }

    private static String resolveUsername(Map<String, Object> claims, Authentication authentication) {
        String dni = normalizeClaim(claims.get("dni"));
        if (dni != null) {
            return dni;
        }
        String preferredUsername = normalizeClaim(claims.get("preferred_username"));
        if (preferredUsername != null) {
            return preferredUsername;
        }
        String subject = normalizeClaim(claims.get("sub"));
        if (subject != null) {
            return subject;
        }
        String principalName = normalizeClaim(authentication.getName());
        return principalName != null ? principalName : MaintenanceOrderFallbackConstants.ANONYMOUS_ACTOR;
    }

    private static Set<String> extractNormalizedRoles(Authentication authentication) {
        if (authentication.getAuthorities() == null) {
            return Set.of();
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority != null && !authority.isBlank())
                .map(authority -> authority.startsWith(ROLE_PREFIX)
                        ? authority.substring(ROLE_PREFIX.length())
                        : authority)
                .collect(Collectors.toUnmodifiableSet());
    }

    private static String normalizeClaim(Object value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.toString().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
