package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;

/**
 * Embedded MongoDB document for technical discharge reports.
 * Persists dischargeDate as a UTC Instant (BSON ISODate).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TechnicalDischargeReportDocument {

    @Field("technicalVerdict")
    private String technicalVerdict;

    @Field("testsPerformed")
    private String testsPerformed;

    @Field("exitMileage")
    private Integer exitMileage;

    @Field("dischargeDate")
    private Instant dischargeDate;

    @Field("approvedByDni")
    private String approvedByDni;

    @Field("remarks")
    private String remarks;

    @Field("mediaUrl")
    private String mediaUrl;
}
