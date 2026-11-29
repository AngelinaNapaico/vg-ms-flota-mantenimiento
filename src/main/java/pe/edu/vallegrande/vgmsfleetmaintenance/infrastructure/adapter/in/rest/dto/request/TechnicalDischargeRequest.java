package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.OrderValidationLimits;

import java.math.BigDecimal;

/**
 * Request DTO for recording the technical discharge report and vehicle return.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload for technical conformity and vehicle discharge")
public class TechnicalDischargeRequest {

    @NotBlank(message = "El dictamen técnico de conformidad es obligatorio")
    @Size(max = OrderValidationLimits.MAX_DESCRIPTION_LENGTH, message = "El dictamen técnico no puede exceder 1000 caracteres")
    @JsonProperty("technicalVerdict")
    @JsonAlias({"dictamenTecnico", "technicalVerdict"})
    @Schema(description = "Technical inspector verdict", example = "Road-tested; braking and engine systems 100% operational")
    private String technicalVerdict;

    @Size(max = OrderValidationLimits.MAX_DESCRIPTION_LENGTH, message = "Las pruebas realizadas no pueden exceder 1000 caracteres")
    @JsonProperty("testsPerformed")
    @JsonAlias({"pruebasRealizadas", "testsPerformed"})
    @Schema(description = "Mechanical tests executed prior to delivery", example = "Braking test at 60 km/h and 30-minute thermal check")
    private String testsPerformed;

    @NotNull(message = "El kilometraje de salida es obligatorio")
    @PositiveOrZero(message = "El kilometraje de salida debe ser mayor o igual a cero")
    @JsonProperty("exitMileage")
    @JsonAlias({"kilometrajeSalida", "exitMileage"})
    @Schema(description = "Odometer reading upon leaving workshop", example = "85415")
    private Integer exitMileage;

    @DecimalMin(value = OrderValidationLimits.MIN_COST_TEXT, inclusive = true, message = "El costo final no puede ser negativo")
    @DecimalMax(value = OrderValidationLimits.MAX_COST_TEXT, inclusive = true, message = "El costo final no puede exceder 99999999.99")
    @Digits(integer = OrderValidationLimits.MAX_DECIMAL_INTEGER_DIGITS, fraction = OrderValidationLimits.MONETARY_SCALE, message = "El costo final debe tener hasta 8 dígitos enteros y máximo 2 decimales")
    @JsonProperty("finalCost")
    @JsonAlias({"costoFinal", "finalCost"})
    @Schema(description = "Final billed repair cost (PEN)", example = "920.00")
    private BigDecimal finalCost;

    @Size(max = OrderValidationLimits.MAX_DESCRIPTION_LENGTH, message = "Las observaciones no pueden exceder 1000 caracteres")
    @JsonProperty("remarks")
    @JsonAlias({"observaciones", "remarks"})
    @Schema(description = "Delivery and warranty remarks", example = "6-month warranty on parts and labor")
    private String remarks;
}
