package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in.MaintenanceOrderUseCase;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderStatus;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request.AssignWorkshopRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request.CancelOrderRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request.CreateMaintenanceOrderRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request.TechnicalDischargeRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request.UpdateMaintenanceOrderRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.ApiResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.MaintenanceOrderDetailResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.MaintenanceOrderResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.PageResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.mapper.MaintenanceOrderRestMapper;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.security.RoleConstants;
import reactor.core.publisher.Mono;

/**
 * Inbound REST controller exposing bounded queries and lifecycle commands
 * for fleet maintenance orders under a uniform ApiResponse contract.
 */
@Validated
@RestController
@RequestMapping("/api/v1/maintenance-orders")
@RequiredArgsConstructor
@Tag(name = "Fleet Maintenance Orders", description = "Reactive endpoints for managing fleet maintenance order lifecycles")
public class MaintenanceOrderRest {

        private static final int PATH_ID_MAX_LENGTH = 50;
        private static final int ENTITY_ID_MAX_LENGTH = 100;

        private static final String PATH_ID_PATTERN = "^[a-zA-Z0-9_-]+$";

        private final MaintenanceOrderUseCase useCase;

        @GetMapping
        @PreAuthorize(RoleConstants.READ_ROLES)
        @Operation(summary = "List maintenance orders with bounded pagination")
        public Mono<ResponseEntity<ApiResponse<PageResponse<MaintenanceOrderResponse>>>> getAll(
                        @RequestParam(defaultValue = PageRequest.DEFAULT_PAGE_PARAM) @Min(0) int page,
                        @RequestParam(defaultValue = PageRequest.DEFAULT_SIZE_PARAM) @Min(1) @Max(PageRequest.MAX_SIZE) int size) {
                return toPagedOkResponse(
                                useCase.findAll(PageRequest.of(page, size))
                                                .map(result -> PageResponse.from(result,
                                                                MaintenanceOrderRestMapper::toResponse)),
                                "Maintenance orders listed");
        }

        @GetMapping("/{id}")
        @PreAuthorize(RoleConstants.READ_ROLES)
        @Operation(summary = "Get maintenance order by unique ID")
        public Mono<ResponseEntity<ApiResponse<MaintenanceOrderDetailResponse>>> getById(
                        @Parameter(description = "Unique ID of the maintenance order") @PathVariable @NotBlank @Size(min = 1, max = PATH_ID_MAX_LENGTH) @Pattern(regexp = PATH_ID_PATTERN, message = "Invalid ID format") String id) {
                return toDetailResponse(
                                useCase.findById(id).map(MaintenanceOrderRestMapper::toDetailResponse),
                                HttpStatus.OK,
                                "Maintenance order retrieved");
        }

        @GetMapping("/codes/{code}")
        @PreAuthorize(RoleConstants.READ_ROLES)
        @Operation(summary = "Get maintenance order by tenant-scoped tracking code")
        public Mono<ResponseEntity<ApiResponse<MaintenanceOrderDetailResponse>>> getByCode(
                        @Parameter(description = "Order tracking code") @PathVariable @NotBlank @Size(min = 1, max = PATH_ID_MAX_LENGTH) @Pattern(regexp = PATH_ID_PATTERN, message = "Invalid code format") String code,
                        @RequestParam(required = false) @Size(max = ENTITY_ID_MAX_LENGTH) @Pattern(regexp = "^$|^[a-zA-Z0-9_-]+$", message = "Invalid entity ID format") String entityId) {
                return toDetailResponse(
                                useCase.findByCode(code, entityId).map(MaintenanceOrderRestMapper::toDetailResponse),
                                HttpStatus.OK,
                                "Maintenance order retrieved");
        }

        @GetMapping("/resources/{resourceId}")
        @PreAuthorize(RoleConstants.READ_ROLES)
        @Operation(summary = "List maintenance history of an operational resource")
        public Mono<ResponseEntity<ApiResponse<PageResponse<MaintenanceOrderResponse>>>> getByResource(
                        @Parameter(description = "Operational resource ID") @PathVariable @NotBlank @Size(min = 1, max = PATH_ID_MAX_LENGTH) @Pattern(regexp = PATH_ID_PATTERN, message = "Invalid resource ID format") String resourceId,
                        @RequestParam(defaultValue = PageRequest.DEFAULT_PAGE_PARAM) @Min(0) int page,
                        @RequestParam(defaultValue = PageRequest.DEFAULT_SIZE_PARAM) @Min(1) @Max(PageRequest.MAX_SIZE) int size) {
                return toPagedOkResponse(
                                useCase.findByResource(resourceId, PageRequest.of(page, size))
                                                .map(result -> PageResponse.from(result,
                                                                MaintenanceOrderRestMapper::toResponse)),
                                "Resource maintenance orders listed");
        }

        @GetMapping("/entities/{entityId}")
        @PreAuthorize(RoleConstants.READ_ROLES)
        @Operation(summary = "List orders belonging to an entity")
        public Mono<ResponseEntity<ApiResponse<PageResponse<MaintenanceOrderResponse>>>> getByEntity(
                        @Parameter(description = "Entity ID") @PathVariable @NotBlank @Size(min = 1, max = PATH_ID_MAX_LENGTH) @Pattern(regexp = PATH_ID_PATTERN, message = "Invalid entity ID format") String entityId,
                        @RequestParam(defaultValue = PageRequest.DEFAULT_PAGE_PARAM) @Min(0) int page,
                        @RequestParam(defaultValue = PageRequest.DEFAULT_SIZE_PARAM) @Min(1) @Max(PageRequest.MAX_SIZE) int size) {
                return toPagedOkResponse(
                                useCase.findByEntity(entityId, PageRequest.of(page, size))
                                                .map(result -> PageResponse.from(result,
                                                                MaintenanceOrderRestMapper::toResponse)),
                                "Entity maintenance orders listed");
        }

        @GetMapping("/statuses/{status}")
        @PreAuthorize(RoleConstants.READ_ROLES)
        @Operation(summary = "List orders filtered by lifecycle status")
        public Mono<ResponseEntity<ApiResponse<PageResponse<MaintenanceOrderResponse>>>> getByStatus(
                        @Parameter(description = "Order lifecycle status") @PathVariable OrderStatus status,
                        @RequestParam(defaultValue = PageRequest.DEFAULT_PAGE_PARAM) @Min(0) int page,
                        @RequestParam(defaultValue = PageRequest.DEFAULT_SIZE_PARAM) @Min(1) @Max(PageRequest.MAX_SIZE) int size) {
                return toPagedOkResponse(
                                useCase.findByStatus(status, PageRequest.of(page, size))
                                                .map(result -> PageResponse.from(result,
                                                                MaintenanceOrderRestMapper::toResponse)),
                                "Status maintenance orders listed");
        }

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        @PreAuthorize(RoleConstants.WRITE_ROLES)
        @Operation(summary = "Create maintenance order and mark vehicle as UNDER_MAINTENANCE")
        public Mono<ResponseEntity<ApiResponse<MaintenanceOrderDetailResponse>>> create(
                        @Valid @RequestBody CreateMaintenanceOrderRequest request) {
                return toDetailResponse(
                                useCase.create(MaintenanceOrderRestMapper.toDomain(request))
                                                .map(MaintenanceOrderRestMapper::toDetailResponse),
                                HttpStatus.CREATED,
                                "Maintenance order created");
        }

        @PutMapping("/{id}")
        @PreAuthorize(RoleConstants.WRITE_ROLES)
        @Operation(summary = "Update editable details of an open maintenance order")
        public Mono<ResponseEntity<ApiResponse<MaintenanceOrderDetailResponse>>> update(
                        @PathVariable @NotBlank @Size(min = 1, max = PATH_ID_MAX_LENGTH) @Pattern(regexp = PATH_ID_PATTERN, message = "Invalid ID format") String id,
                        @Valid @RequestBody UpdateMaintenanceOrderRequest request) {
                return toDetailResponse(
                                useCase.update(id, MaintenanceOrderRestMapper.toUpdateDetails(request))
                                                .map(MaintenanceOrderRestMapper::toDetailResponse),
                                HttpStatus.OK,
                                "Maintenance order updated");
        }

        @PatchMapping("/{id}/assign-workshop")
        @PreAuthorize(RoleConstants.WRITE_ROLES)
        @Operation(summary = "Assign external workshop and transition order to IN_DIAGNOSIS")
        public Mono<ResponseEntity<ApiResponse<MaintenanceOrderDetailResponse>>> assignWorkshop(
                        @PathVariable @NotBlank @Size(min = 1, max = PATH_ID_MAX_LENGTH) @Pattern(regexp = PATH_ID_PATTERN, message = "Invalid ID format") String id,
                        @Valid @RequestBody AssignWorkshopRequest request) {
                return toDetailResponse(
                                useCase.assignWorkshop(id, MaintenanceOrderRestMapper.toDomain(request))
                                                .map(MaintenanceOrderRestMapper::toDetailResponse),
                                HttpStatus.OK,
                                "Workshop assigned to maintenance order");
        }

        @PatchMapping("/{id}/start-repair")
        @PreAuthorize(RoleConstants.WRITE_ROLES)
        @Operation(summary = "Transition maintenance order to IN_WORKSHOP")
        public Mono<ResponseEntity<ApiResponse<MaintenanceOrderDetailResponse>>> startRepair(
                        @PathVariable @NotBlank @Size(min = 1, max = PATH_ID_MAX_LENGTH) @Pattern(regexp = PATH_ID_PATTERN, message = "Invalid ID format") String id) {
                return toDetailResponse(
                                useCase.startRepair(id).map(MaintenanceOrderRestMapper::toDetailResponse),
                                HttpStatus.OK,
                                "Maintenance repair started");
        }

        @PatchMapping("/{id}/quality-control")
        @PreAuthorize(RoleConstants.WRITE_ROLES)
        @Operation(summary = "Transition maintenance order to IN_QUALITY_CONTROL")
        public Mono<ResponseEntity<ApiResponse<MaintenanceOrderDetailResponse>>> passToQualityControl(
                        @PathVariable @NotBlank @Size(min = 1, max = PATH_ID_MAX_LENGTH) @Pattern(regexp = PATH_ID_PATTERN, message = "Invalid ID format") String id) {
                return toDetailResponse(useCase.passToQualityControl(id)
                                .map(MaintenanceOrderRestMapper::toDetailResponse), HttpStatus.OK,
                                "Order moved to quality control");
        }

        @PostMapping("/{id}/technical-discharge")
        @PreAuthorize(RoleConstants.CRITICAL_OPERATION_ROLES)
        @Operation(summary = "Issue technical discharge and restore resource availability")
        public Mono<ResponseEntity<ApiResponse<MaintenanceOrderDetailResponse>>> issueTechnicalDischarge(
                        @PathVariable @NotBlank @Size(min = 1, max = PATH_ID_MAX_LENGTH) @Pattern(regexp = PATH_ID_PATTERN, message = "Invalid ID format") String id,
                        @Valid @RequestBody TechnicalDischargeRequest request) {
                return toDetailResponse(
                                useCase.issueTechnicalDischarge(id, MaintenanceOrderRestMapper.toDomain(request))
                                                .map(MaintenanceOrderRestMapper::toDetailResponse),
                                HttpStatus.OK,
                                "Technical discharge issued");
        }

        @PatchMapping("/{id}/cancel")
        @PreAuthorize(RoleConstants.CRITICAL_OPERATION_ROLES)
        @Operation(summary = "Cancel maintenance order and restore resource availability")
        public Mono<ResponseEntity<ApiResponse<MaintenanceOrderDetailResponse>>> cancel(
                        @PathVariable @NotBlank @Size(min = 1, max = PATH_ID_MAX_LENGTH) @Pattern(regexp = PATH_ID_PATTERN, message = "Invalid ID format") String id,
                        @Valid @RequestBody CancelOrderRequest request) {
                return toDetailResponse(
                                useCase.cancel(id, request.getReason(), "")
                                                .map(MaintenanceOrderRestMapper::toDetailResponse),
                                HttpStatus.OK,
                                "Maintenance order cancelled");
        }

        private Mono<ResponseEntity<ApiResponse<PageResponse<MaintenanceOrderResponse>>>> toPagedOkResponse(
                        Mono<PageResponse<MaintenanceOrderResponse>> pageMono,
                        String message) {
                return pageMono
                                .map(pageData -> ResponseEntity
                                                .ok(ApiResponse.success(HttpStatus.OK, message, pageData)));
        }

        private Mono<ResponseEntity<ApiResponse<MaintenanceOrderDetailResponse>>> toDetailResponse(
                        Mono<MaintenanceOrderDetailResponse> orderMono,
                        HttpStatus status,
                        String message) {
                return orderMono
                                .map(dto -> ResponseEntity.status(status)
                                                .body(ApiResponse.success(status, message, dto)));
        }
}
