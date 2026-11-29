package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.OrderValidationLimits;

/**
 * Request DTO for updating editable fields of an active maintenance order.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload for updating an active maintenance order")
public class UpdateMaintenanceOrderRequest {

    @Size(max = OrderValidationLimits.MAX_SHORT_TEXT_LENGTH, message = "El motivo no puede exceder 500 caracteres")
    @JsonProperty("failureReason")
    @JsonAlias({ "motivoFalla", "motivoAveria", "failureReason" })
    @Schema(description = "Updated failure description", example = "Preventive brake and oil replacement")
    private String failureReason;

    @Min(value = 0, message = "El kilometraje no puede ser negativo")
    @JsonProperty("reportedMileage")
    @JsonAlias({ "kilometrajeReportado", "reportedMileage" })
    @Schema(description = "Updated odometer reading", example = "85500")
    private Integer reportedMileage;

    @JsonProperty("priority")
    @JsonAlias({ "prioridad", "priority" })
    @Schema(description = "Operational urgency level", example = "HIGH")
    private OrderPriority priority;

    @Size(max = OrderValidationLimits.MAX_SHORT_TEXT_LENGTH, message = "Las observaciones no pueden exceder 500 caracteres")
    @JsonProperty("remarks")
    @JsonAlias({ "observaciones", "remarks" })
    @Schema(description = "Additional remarks", example = "Priority elevated by headquarters")
    private String remarks;

    @Size(max = OrderValidationLimits.MAX_ID_LENGTH, message = "El ID del incidente no puede exceder 100 caracteres")
    @Pattern(regexp = "^$|^[a-fA-F0-9]{24}$|^[a-zA-Z0-9_-]+$", message = "El ID del incidente contiene caracteres no permitidos")
    @JsonProperty("incidentId")
    @JsonAlias({ "incidenteId", "incidentId" })
    @Schema(description = "Associated incident identifier", example = "7b5f792c7c84938ece21b113")
    private String incidentId;

    @Valid
    @JsonProperty("workshopDetail")
    @JsonAlias({ "detalleTaller", "workshopDetail" })
    @Schema(description = "Optional workshop assignment updates")
    private AssignWorkshopRequest workshopDetail;

    @JsonIgnore
    @AssertTrue(message = "Debe proporcionar al menos un campo válido para actualizar")
    public boolean isAtLeastOneFieldPresent() {
        return (failureReason != null && !failureReason.isBlank())
                || reportedMileage != null
                || priority != null
                || (remarks != null && !remarks.isBlank())
                || (incidentId != null && !incidentId.isBlank())
                || workshopDetail != null;
    }
}
