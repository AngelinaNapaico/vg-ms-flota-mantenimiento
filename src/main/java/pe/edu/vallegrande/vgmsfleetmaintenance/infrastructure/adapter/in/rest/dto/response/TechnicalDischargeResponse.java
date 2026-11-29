package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * REST response DTO for technical discharge report details.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Technical discharge and conformity report")
public class TechnicalDischargeResponse {

    @JsonProperty("technicalVerdict")
    @Schema(description = "Inspector technical verdict", example = "Road-tested; 100% operational")
    private String technicalVerdict;

    @JsonProperty("testsPerformed")
    @Schema(description = "Mechanical tests performed", example = "Braking test at 60 km/h and thermal check")
    private String testsPerformed;

    @JsonProperty("exitMileage")
    @Schema(description = "Exit odometer reading", example = "85415")
    private Integer exitMileage;

    @JsonProperty("dischargeDate")
    @Schema(description = "Discharge UTC timestamp (ISO-8601)")
    private Instant dischargeDate;

    @JsonProperty("approvedByDni")
    @Schema(description = "Approving inspector identity", example = "71234567")
    private String approvedByDni;

    @JsonProperty("remarks")
    @Schema(description = "Final maintenance remarks", example = "Next scheduled service at 90,000 km")
    private String remarks;

    @JsonProperty("mediaUrl")
    @Schema(description = "Supporting evidence URL", example = "https://res.cloudinary.com/vallegrande/acta.pdf")
    private String mediaUrl;
}
