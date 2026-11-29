package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.OrderValidationLimits;

/**
 * Request DTO for substantiated cancellation of a maintenance order.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload for cancelling a maintenance order")
public class CancelOrderRequest {

    @NotBlank(message = "El motivo de la cancelación es obligatorio")
    @Size(max = OrderValidationLimits.MAX_SHORT_TEXT_LENGTH, message = "El motivo de la cancelación no puede exceder 500 caracteres")
    @JsonProperty("reason")
    @JsonAlias({ "motivo", "reason" })
    @Schema(description = "Operational justification for cancellation", example = "False alarm verified; vehicle cleared for patrol")
    private String reason;
}
