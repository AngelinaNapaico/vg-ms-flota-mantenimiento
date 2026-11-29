package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.MaintenanceType;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderStatus;

import java.time.Instant;

/**
 * Detailed REST response DTO for a single fleet maintenance order.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Detailed fleet maintenance order record")
public class MaintenanceOrderDetailResponse {

    @Schema(description = "Unique order identifier", example = "64a4eb5a0bc35225f9459ce1")
    private String id;

    @JsonProperty("orderCode")
    @Schema(description = "Institutional tracking code", example = "ORD-2026-0001")
    private String orderCode;

    @JsonProperty("resourceId")
    @Schema(description = "Operational resource identifier", example = "64a4eb5a0bc35225f9459ce2")
    private String resourceId;

    @JsonProperty("resourcePlate")
    @Schema(description = "Vehicle license plate", example = "EUA-911")
    private String resourcePlate;

    @JsonProperty("entityId")
    @Schema(description = "Owning entity identifier", example = "ENT-001")
    private String entityId;

    @JsonProperty("reportedByDni")
    @Schema(description = "Reporter identity", example = "71234567")
    private String reportedByDni;

    @JsonProperty("incidentId")
    @Schema(description = "Linked incident identifier", example = "INC-2026-002")
    private String incidentId;

    @JsonProperty("maintenanceType")
    @Schema(description = "Maintenance category")
    private MaintenanceType maintenanceType;

    @JsonProperty("orderStatus")
    @Schema(description = "Current lifecycle status")
    private OrderStatus orderStatus;

    @JsonProperty("priority")
    @Schema(description = "Priority level")
    private OrderPriority priority;

    @JsonProperty("failureReason")
    @Schema(description = "Failure symptom or requirement", example = "Brake system failure")
    private String failureReason;

    @JsonProperty("reportedMileage")
    @Schema(description = "Intake odometer reading", example = "85400")
    private Integer reportedMileage;

    @JsonProperty("workshopDetail")
    @Schema(description = "Assigned workshop details")
    private WorkshopDetailResponse workshopDetail;

    @JsonProperty("technicalDischargeReport")
    @Schema(description = "Technical discharge and conformity report")
    private TechnicalDischargeResponse technicalDischargeReport;

    @JsonProperty("remarks")
    @Schema(description = "Operational remarks")
    private String remarks;

    @JsonProperty("status")
    @Schema(description = "Record status (A: Active, I: Inactive)", example = "A")
    private String status;

    @JsonProperty("createdAt")
    @Schema(description = "Creation UTC timestamp (ISO-8601)")
    private Instant createdAt;

    @JsonProperty("updatedAt")
    @Schema(description = "Last update UTC timestamp (ISO-8601)")
    private Instant updatedAt;

    @JsonProperty("codigoOrden")
    public String getOrderCodeCompat() { return orderCode; }

    @JsonProperty("recursoId")
    public String getResourceIdCompat() { return resourceId; }

    @JsonProperty("recursoPlaca")
    public String getResourcePlateCompat() { return resourcePlate; }

    @JsonProperty("entidadId")
    public String getEntityIdCompat() { return entityId; }

    @JsonProperty("motivoAveria")
    public String getFailureReasonCompat() { return failureReason; }

    @JsonProperty("kilometrajeReportado")
    public Integer getReportedMileageCompat() { return reportedMileage; }

    @JsonProperty("observaciones")
    public String getRemarksCompat() { return remarks; }

    @JsonProperty("creadoEn")
    public Instant getCreatedAtCompat() { return createdAt; }

    @JsonProperty("actualizadoEn")
    public Instant getUpdatedAtCompat() { return updatedAt; }

    @JsonProperty("detalleTaller")
    public WorkshopDetailResponse getWorkshopDetailCompat() { return workshopDetail; }

    @JsonProperty("informeAltaTecnica")
    public TechnicalDischargeResponse getTechnicalDischargeReportCompat() { return technicalDischargeReport; }
}
