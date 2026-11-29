package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * REST response DTO for workshop assignment details.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Assigned mechanical workshop details")
public class WorkshopDetailResponse {

    @JsonProperty("workshopName")
    @Schema(description = "Workshop commercial name", example = "Taller Central Canete")
    private String workshopName;

    @JsonProperty("workshopRuc")
    @Schema(description = "Workshop tax ID", example = "20601234567")
    private String workshopRuc;

    @JsonProperty("mechanicInCharge")
    @Schema(description = "Lead mechanic in charge", example = "Ing. Roberto Galvez")
    private String mechanicInCharge;

    @JsonProperty("contactPhone")
    @Schema(description = "Contact phone", example = "987654321")
    private String contactPhone;

    @JsonProperty("workshopAddress")
    @Schema(description = "Workshop physical address", example = "Av. 28 de Julio 450")
    private String workshopAddress;

    @JsonProperty("estimatedCost")
    @Schema(description = "Initial quoted cost", example = "1500.00")
    private BigDecimal estimatedCost;

    @JsonProperty("finalCost")
    @Schema(description = "Final billed cost", example = "1450.00")
    private BigDecimal finalCost;

    @JsonProperty("estimatedDeliveryDate")
    @Schema(description = "Estimated delivery UTC timestamp (ISO-8601)")
    private Instant estimatedDeliveryDate;

    @JsonProperty("initialDiagnosis")
    @Schema(description = "Preliminary diagnosis", example = "Brake pad and rotor replacement")
    private String initialDiagnosis;
}
