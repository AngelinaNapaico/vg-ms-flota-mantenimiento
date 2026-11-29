package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.MaintenanceType;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.OrderValidationLimits;

/**
 * Request DTO for registering a new fleet maintenance order.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload for registering a fleet maintenance order")
public class CreateMaintenanceOrderRequest {

    @NotBlank(message = "El ID del recurso operativo es obligatorio")
    @Size(max = OrderValidationLimits.MAX_ID_LENGTH, message = "El ID del recurso no puede exceder 100 caracteres")
    @Pattern(regexp = "^[a-fA-F0-9]{24}$|^[a-zA-Z0-9_-]+$", message = "El ID del recurso contiene caracteres no permitidos")
    @JsonProperty("resourceId")
    @JsonAlias({ "recursoId", "resourceId" })
    @Schema(description = "Operational resource identifier", example = "68ef45d12a8934bc78901234")
    private String resourceId;

    @NotBlank(message = "La placa del vehículo es obligatoria")
    @Size(max = OrderValidationLimits.MAX_PLATE_LENGTH, message = "La placa no puede exceder 20 caracteres")
    @Pattern(regexp = "^[a-zA-Z0-9-]+$", message = "La placa contiene caracteres no permitidos")
    @JsonProperty("resourcePlate")
    @JsonAlias({ "recursoPlaca", "resourcePlate" })
    @Schema(description = "Vehicle license plate", example = "POL-102")
    private String resourcePlate;

    @NotBlank(message = "El ID de la entidad propietaria es obligatorio")
    @Size(max = OrderValidationLimits.MAX_ID_LENGTH, message = "El ID de entidad no puede exceder 100 caracteres")
    @Pattern(regexp = "^[a-fA-F0-9]{24}$|^[a-zA-Z0-9_-]+$", message = "El ID de la entidad contiene caracteres no permitidos")
    @JsonProperty("entityId")
    @JsonAlias({ "entidadId", "entityId" })
    @Schema(description = "Owning entity identifier", example = "65ab12c98d7123ef45678901")
    private String entityId;

    @Size(max = OrderValidationLimits.MAX_ID_LENGTH, message = "El ID del incidente no puede exceder 100 caracteres")
    @Pattern(regexp = "^[a-fA-F0-9]{24}$|^[a-zA-Z0-9_-]+$", message = "El ID del incidente contiene caracteres no permitidos")
    @JsonProperty("incidentId")
    @JsonAlias({ "incidenteId", "incidentId" })
    @Schema(description = "Associated incident identifier if applicable", example = "7b5f792c7c84938ece21b113")
    private String incidentId;

    @NotNull(message = "El tipo de mantenimiento es obligatorio")
    @JsonProperty("maintenanceType")
    @JsonAlias({ "tipoMantenimiento", "maintenanceType" })
    @Schema(description = "Nature of mechanical intervention", example = "CORRECTIVE_ACCIDENT")
    private MaintenanceType maintenanceType;

    @NotNull(message = "La prioridad de atención es obligatoria")
    @JsonProperty("priority")
    @JsonAlias({ "prioridad", "priority" })
    @Schema(description = "Operational urgency level", example = "HIGH")
    private OrderPriority priority;

    @NotBlank(message = "El motivo de la falla o solicitud es obligatorio")
    @Size(max = OrderValidationLimits.MAX_DESCRIPTION_LENGTH, message = "El motivo de la falla no puede exceder 1000 caracteres")
    @JsonProperty("failureReason")
    @JsonAlias({ "motivoFalla", "failureReason" })
    @Schema(description = "Failure symptom or technical requirement", example = "Brake pressure loss after pursuit")
    private String failureReason;

    @Min(value = 0, message = "El kilometraje reportado debe ser mayor o igual a cero")
    @JsonProperty("reportedMileage")
    @JsonAlias({ "kilometrajeReportado", "reportedMileage" })
    @Schema(description = "Current vehicle odometer reading", example = "84500")
    private Integer reportedMileage;

    @Size(max = OrderValidationLimits.MAX_DESCRIPTION_LENGTH, message = "Las observaciones no pueden exceder 1000 caracteres")
    @JsonProperty("remarks")
    @JsonAlias({ "observaciones", "remarks" })
    @Schema(description = "Additional operational notes", example = "Vehicle immobilized at Canete depot")
    private String remarks;
}
