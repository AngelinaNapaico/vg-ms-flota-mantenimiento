package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageResult;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document.MaintenanceOrderDocument;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.repository.MaintenanceOrderRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaintenanceOrderPaginationOwnershipTest {

    private static final String ENTITY_A = "entity-A";
    private static final String ALICE = "owner-A";
    private static final String BOB = "owner-B";

    @Mock
    private MaintenanceOrderRepository repository;

    private MaintenanceOrderPersistenceAdapter adapter;
    private List<MaintenanceOrderDocument> documents;

    @BeforeEach
    void setUp() {
        adapter = new MaintenanceOrderPersistenceAdapter(repository);
        documents = List.of(
                document("A-ALICE-1", ENTITY_A, ALICE, "2026-10-08T00:00:00Z"),
                document("A-BOB-1", ENTITY_A, BOB, "2026-10-07T00:00:00Z"),
                document("A-ALICE-2", ENTITY_A, ALICE, "2026-10-06T00:00:00Z"),
                document("B-BOB-1", "entity-B", BOB, "2026-10-05T00:00:00Z"),
                document("A-ALICE-3", ENTITY_A, ALICE, "2026-10-04T00:00:00Z"),
                document("B-ALICE-1", "entity-B", ALICE, "2026-10-03T00:00:00Z"),
                document("A-BOB-2", ENTITY_A, BOB, "2026-10-02T00:00:00Z"),
                document("B-BOB-2", "entity-B", BOB, "2026-10-01T00:00:00Z"));

        lenient().when(repository.findAllBy(any(Pageable.class)))
                .thenAnswer(invocation -> page(documents, invocation.getArgument(0)));
        lenient().when(repository.count()).thenReturn(Mono.just((long) documents.size()));
        lenient().when(repository.findByEntityId(eq(ENTITY_A), any(Pageable.class)))
                .thenAnswer(invocation -> page(filtered(doc -> ENTITY_A.equals(doc.getEntityId())), invocation.getArgument(1)));
        lenient().when(repository.countByEntityId(ENTITY_A))
                .thenReturn(Mono.just((long) filtered(doc -> ENTITY_A.equals(doc.getEntityId())).size()));
        lenient().when(repository.findByEntityIdAndReportedByDni(eq(ENTITY_A), any(), any(Pageable.class)))
                .thenAnswer(invocation -> {
                    String owner = invocation.getArgument(1);
                    return page(filtered(doc -> ENTITY_A.equals(doc.getEntityId()) && owner.equals(doc.getReportedByDni())),
                            invocation.getArgument(2));
                });
        lenient().when(repository.countByEntityIdAndReportedByDni(eq(ENTITY_A), any()))
                .thenAnswer(invocation -> Mono.just((long) filtered(doc -> ENTITY_A.equals(doc.getEntityId())
                        && invocation.getArgument(1).equals(doc.getReportedByDni())).size()));
    }

    @Test
    void globalSuperAdminSeesAllTenantsAcrossPagesWithGlobalTotals() {
        assertPage(adapter.findAll(new PageRequest(0, 3)), auth("SUPER_ADMIN", null, "root"), 0, 8,
                "A-ALICE-1", "A-BOB-1", "A-ALICE-2");
        assertPage(adapter.findAll(new PageRequest(1, 3)), auth("SUPER_ADMIN", null, "root"), 1, 8,
                "B-BOB-1", "A-ALICE-3", "B-ALICE-1");
        assertPage(adapter.findAll(new PageRequest(2, 3)), auth("SUPER_ADMIN", null, "root"), 2, 8,
                "A-BOB-2", "B-BOB-2");
    }

    @Test
    void entityWideAdministratorSeesOnlyItsTenantAcrossPages() {
        assertPage(adapter.findAll(new PageRequest(0, 2)), auth("ENTIDAD_ADMIN", ENTITY_A, "entity-admin"), 0, 5,
                "A-ALICE-1", "A-BOB-1");
        assertPage(adapter.findAll(new PageRequest(1, 2)), auth("ENTIDAD_ADMIN", ENTITY_A, "entity-admin"), 1, 5,
                "A-ALICE-2", "A-ALICE-3");
        assertPage(adapter.findAll(new PageRequest(2, 2)), auth("ENTIDAD_ADMIN", ENTITY_A, "entity-admin"), 2, 5,
                "A-BOB-2");
    }

    @Test
    void citizenSeesOnlyOwnOrdersInItsTenantAcrossPages() {
        assertPage(adapter.findAll(new PageRequest(0, 2)), auth("CIUDADANO", ENTITY_A, ALICE), 0, 3,
                "A-ALICE-1", "A-ALICE-2");
        assertPage(adapter.findAll(new PageRequest(1, 2)), auth("CIUDADANO", ENTITY_A, ALICE), 1, 3,
                "A-ALICE-3");
    }

    @Test
    void entityOperatorSeesOnlyOwnOrdersInItsTenantAcrossPages() {
        assertPage(adapter.findAll(new PageRequest(0, 1)), auth("OPERADOR_ENTIDAD", ENTITY_A, BOB), 0, 2,
                "A-BOB-1");
        assertPage(adapter.findAll(new PageRequest(1, 1)), auth("OPERADOR_ENTIDAD", ENTITY_A, BOB), 1, 2,
                "A-BOB-2");
    }

    @Test
    void globalRoleWithEntityClaimFiltersResourceBeforePagingAndCounting() {
        List<MaintenanceOrderDocument> sameResourceAcrossTenants = List.of(
                document("B-RESOURCE-1", "entity-B", BOB, "2026-10-08T00:00:00Z", "resource-shared"),
                document("B-RESOURCE-2", "entity-B", BOB, "2026-10-07T00:00:00Z", "resource-shared"),
                document("A-RESOURCE-1", ENTITY_A, ALICE, "2026-10-06T00:00:00Z", "resource-shared"),
                document("A-RESOURCE-2", ENTITY_A, BOB, "2026-10-05T00:00:00Z", "resource-shared"),
                document("A-RESOURCE-3", ENTITY_A, ALICE, "2026-10-04T00:00:00Z", "resource-shared"));
        lenient().when(repository.findByResourceId(eq("resource-shared"), any(Pageable.class)))
                .thenAnswer(invocation -> page(sameResourceAcrossTenants, invocation.getArgument(1)));
        lenient().when(repository.countByResourceId("resource-shared"))
                .thenReturn(Mono.just((long) sameResourceAcrossTenants.size()));
        when(repository.findByEntityIdAndResourceId(eq(ENTITY_A), eq("resource-shared"), any(Pageable.class)))
                .thenAnswer(invocation -> page(sameResourceAcrossTenants.stream()
                        .filter(doc -> ENTITY_A.equals(doc.getEntityId())).toList(), invocation.getArgument(2)));
        when(repository.countByEntityIdAndResourceId(ENTITY_A, "resource-shared"))
                .thenReturn(Mono.just(3L));

        assertPage(adapter.findByResourceId("resource-shared", new PageRequest(0, 2)),
                auth("SUPER_ADMIN", ENTITY_A, "root"), 0, 3,
                "A-RESOURCE-1", "A-RESOURCE-2");
    }

    private void assertPage(Mono<PageResult<MaintenanceOrder>> result,
            AbstractAuthenticationToken authentication,
            int pageNumber,
            long total,
            String... expectedOrderCodes) {
        StepVerifier.create(result.contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication)))
                .assertNext(page -> {
                    assertEquals(pageNumber, page.page());
                    assertEquals(expectedOrderCodes.length, page.content().size());
                    assertEquals(total, page.totalElements());
                    assertEquals((int) Math.ceil((double) total / page.size()), page.totalPages());
                    assertEquals(List.of(expectedOrderCodes),
                            page.content().stream().map(MaintenanceOrder::getOrderCode).toList());
                })
                .verifyComplete();
    }

    private AbstractAuthenticationToken auth(String role, String entityId, String actor) {
        Jwt.Builder builder = Jwt.withTokenValue("characterization-token")
                .header("alg", "none")
                .claim("dni", actor);
        if (entityId != null) {
            builder.claim("eid", entityId);
        }
        return new JwtAuthenticationToken(builder.build(), List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    private List<MaintenanceOrderDocument> filtered(Predicate<MaintenanceOrderDocument> predicate) {
        return documents.stream().filter(predicate).sorted(Comparator.comparing(MaintenanceOrderDocument::getCreatedAt)
                .reversed()).toList();
    }

    private Flux<MaintenanceOrderDocument> page(List<MaintenanceOrderDocument> source, Pageable pageable) {
        List<MaintenanceOrderDocument> sorted = source.stream()
                .sorted(Comparator.comparing(MaintenanceOrderDocument::getCreatedAt).reversed())
                .toList();
        int start = (int) pageable.getOffset();
        return Flux.fromIterable(sorted.subList(Math.min(start, sorted.size()),
                Math.min(start + pageable.getPageSize(), sorted.size())));
    }

    private MaintenanceOrderDocument document(String code, String entityId, String owner, String createdAt) {
        return document(code, entityId, owner, createdAt, "resource-" + code);
    }

    private MaintenanceOrderDocument document(
            String code, String entityId, String owner, String createdAt, String resourceId) {
        Instant timestamp = Instant.parse(createdAt);
        return MaintenanceOrderDocument.builder()
                .id("id-" + code)
                .orderCode(code)
                .resourceId(resourceId)
                .resourcePlate("PLATE-" + code)
                .entityId(entityId)
                .reportedByDni(owner)
                .maintenanceType("PREVENTIVE")
                .orderStatus("REGISTERED")
                .priority("HIGH")
                .failureReason("Characterization order")
                .status("A")
                .active(true)
                .version(0L)
                .createdAt(timestamp)
                .updatedAt(timestamp)
                .build();
    }
}
