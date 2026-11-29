package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.OrderValidationLimits;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

/**
 * Request DTO for external workshop assignment and initial cost quotation.
 * Estimated delivery timestamp uses Instant (UTC ISO-8601), accepting local
 * Peru operational timestamps (America/Lima) when timezone offset is omitted.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload for assigning an external mechanical workshop")
public class AssignWorkshopRequest {

    private static final ZoneId OPERATIONAL_ZONE = ZoneId.of("America/Lima");

    @NotBlank(message = "El nombre o razón social del taller es obligatorio")
    @Size(max = OrderValidationLimits.MAX_WORKSHOP_NAME_LENGTH, message = "El nombre del taller no puede exceder 150 caracteres")
    @JsonProperty("workshopName")
    @JsonAlias({ "nombreTaller", "workshopName" })
    @Schema(description = "Commercial workshop name", example = "Taller Central Municipal")
    private String workshopName;

    @Pattern(regexp = "^$|^[0-9]{11}$", message = "El RUC del taller debe tener 11 dígitos numéricos")
    @JsonProperty("workshopRuc")
    @JsonAlias({ "rucTaller", "workshopRuc" })
    @Schema(description = "Workshop tax ID (11 digits)", example = "20601234567")
    private String workshopRuc;

    @Size(max = OrderValidationLimits.MAX_PERSON_NAME_LENGTH, message = "El nombre del mecánico no puede exceder 100 caracteres")
    @JsonProperty("mechanicInCharge")
    @JsonAlias({ "mecanicoResponsable", "mechanicInCharge" })
    @Schema(description = "Lead mechanic in charge", example = "Ing. Roberto Galvez")
    private String mechanicInCharge;

    @Pattern(regexp = "^$|^[0-9+() -]{7,20}$", message = "El teléfono debe tener un formato válido (entre 7 y 20 caracteres)")
    @JsonProperty("contactPhone")
    @JsonAlias({ "telefonoContacto", "contactPhone" })
    @Schema(description = "Workshop contact phone", example = "987654321")
    private String contactPhone;

    @Size(max = OrderValidationLimits.MAX_ADDRESS_LENGTH, message = "La dirección no puede exceder 250 caracteres")
    @JsonProperty("workshopAddress")
    @JsonAlias({ "direccionTaller", "workshopAddress" })
    @Schema(description = "Physical workshop address", example = "Av. Libertadores 1045, San Vicente")
    private String workshopAddress;

    @DecimalMin(value = OrderValidationLimits.MIN_COST_TEXT, inclusive = true, message = "El costo estimado no puede ser negativo")
    @DecimalMax(value = OrderValidationLimits.MAX_COST_TEXT, inclusive = true, message = "El costo estimado no puede exceder 99999999.99")
    @Digits(integer = OrderValidationLimits.MAX_DECIMAL_INTEGER_DIGITS, fraction = OrderValidationLimits.MONETARY_SCALE, message = "El costo estimado debe tener hasta 8 dígitos enteros y máximo 2 decimales")
    @JsonProperty("estimatedCost")
    @JsonAlias({ "costoEstimado", "estimatedCost" })
    @Schema(description = "Initial quoted cost (PEN)", example = "1500.00")
    private BigDecimal estimatedCost;

    @FutureOrPresent(message = "La fecha estimada de entrega debe ser presente o futura")
    @JsonDeserialize(using = FlexibleInstantDeserializer.class)
    @JsonProperty("estimatedDeliveryDate")
    @JsonAlias({ "fechaEstimadaEntrega", "estimatedDeliveryDate" })
    @Schema(description = "Estimated completion timestamp (ISO-8601 UTC)", example = "2027-10-28T18:00:00Z")
    private Instant estimatedDeliveryDate;

    @Size(max = OrderValidationLimits.MAX_DESCRIPTION_LENGTH, message = "El diagnóstico inicial no puede exceder 1000 caracteres")
    @JsonProperty("initialDiagnosis")
    @JsonAlias({ "diagnosticoInicial", "initialDiagnosis", "trabajoRealizar", "workDescription", "diagnostico" })
    @Schema(description = "Preliminary diagnosis or work to execute", example = "Shock absorber replacement and alignment")
    private String initialDiagnosis;

    public static class FlexibleInstantDeserializer extends JsonDeserializer<Instant> {

        @Override
        public Instant deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            String raw = parser.getValueAsString();
            if (raw == null || raw.isBlank()) {
                return null;
            }
            String text = raw.trim();
            try {
                return Instant.parse(text);
            } catch (DateTimeParseException ignoredInstant) {
                return parseRegionalOrOffsetTimestamp(parser, text);
            }
        }

        private Instant parseRegionalOrOffsetTimestamp(JsonParser parser, String text) throws IOException {
            try {
                return OffsetDateTime.parse(text).toInstant();
            } catch (DateTimeParseException ignoredOffset) {
                return parseOperationalLocalTimestamp(parser, text);
            }
        }

        private Instant parseOperationalLocalTimestamp(JsonParser parser, String text) throws IOException {
            try {
                return LocalDateTime.parse(text).atZone(OPERATIONAL_ZONE).toInstant();
            } catch (DateTimeParseException ignoredDateTime) {
                try {
                    return LocalDate.parse(text).atStartOfDay(OPERATIONAL_ZONE).toInstant();
                } catch (DateTimeParseException ex) {
                    throw new com.fasterxml.jackson.databind.exc.InvalidFormatException(
                            parser, "Invalid ISO-8601 timestamp format", text, Instant.class);
                }
            }
        }
    }
}
