package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Embedded MongoDB document for workshop assignment details.
 * Monetary fields are stored as BSON Decimal128 and delivery timestamp as UTC
 * Instant (BSON ISODate).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkshopDetailDocument {

    @Field("workshopName")
    private String workshopName;

    @Field("workshopRuc")
    private String workshopRuc;

    @Field("mechanicInCharge")
    private String mechanicInCharge;

    @Field("contactPhone")
    private String contactPhone;

    @Field("workshopAddress")
    private String workshopAddress;

    @Field(value = "estimatedCost", targetType = FieldType.DECIMAL128)
    private BigDecimal estimatedCost;

    @Field(value = "finalCost", targetType = FieldType.DECIMAL128)
    private BigDecimal finalCost;

    @Field("estimatedDeliveryDate")
    private Instant estimatedDeliveryDate;

    @Field("initialDiagnosis")
    private String initialDiagnosis;
}
