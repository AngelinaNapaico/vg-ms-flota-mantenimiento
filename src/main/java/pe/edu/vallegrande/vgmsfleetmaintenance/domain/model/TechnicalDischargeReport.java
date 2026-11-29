package pe.edu.vallegrande.vgmsfleetmaintenance.domain.model;

import lombok.Getter;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;

import java.time.Instant;

/**
 * Domain value entity representing the technical discharge and conformity report.
 * Enforces mandatory technical verdict and non-negative exit mileage at creation.
 */
@Getter
public class TechnicalDischargeReport {

    private final String technicalVerdict;
    private final String testsPerformed;
    private final Integer exitMileage;
    private final Instant dischargeDate;
    private final String approvedByDni;
    private final String remarks;
    private final String mediaUrl;

    private TechnicalDischargeReport(
            String technicalVerdict,
            String testsPerformed,
            Integer exitMileage,
            Instant dischargeDate,
            String approvedByDni,
            String remarks,
            String mediaUrl) {
        this.technicalVerdict = technicalVerdict;
        this.testsPerformed = testsPerformed;
        this.exitMileage = exitMileage;
        this.dischargeDate = dischargeDate;
        this.approvedByDni = approvedByDni;
        this.remarks = remarks;
        this.mediaUrl = mediaUrl;
    }

    public static TechnicalDischargeReport create(
            String technicalVerdict,
            String testsPerformed,
            Integer exitMileage,
            Instant dischargeDate,
            String approvedByDni,
            String remarks,
            String mediaUrl) {
        if (technicalVerdict == null || technicalVerdict.trim().isEmpty()) {
            throw new DomainException("Technical verdict is mandatory to issue a technical discharge");
        }
        if (exitMileage == null || exitMileage < 0) {
            throw new DomainException("Exit mileage must be zero or positive");
        }
        Instant effectiveDate = dischargeDate != null ? dischargeDate : Instant.now();
        return new TechnicalDischargeReport(
                technicalVerdict.trim(),
                testsPerformed,
                exitMileage,
                effectiveDate,
                approvedByDni,
                remarks,
                mediaUrl);
    }

    public static TechnicalDischargeReport rehydrate(
            String technicalVerdict,
            String testsPerformed,
            Integer exitMileage,
            Instant dischargeDate,
            String approvedByDni,
            String remarks,
            String mediaUrl) {
        return new TechnicalDischargeReport(
                technicalVerdict,
                testsPerformed,
                exitMileage,
                dischargeDate,
                approvedByDni,
                remarks,
                mediaUrl);
    }

    public TechnicalDischargeReport withApprovedBy(String approverActor) {
        if (approverActor == null || approverActor.isBlank()) {
            return this;
        }
        return new TechnicalDischargeReport(
                this.technicalVerdict,
                this.testsPerformed,
                this.exitMileage,
                this.dischargeDate != null ? this.dischargeDate : Instant.now(),
                approverActor.trim(),
                this.remarks,
                this.mediaUrl);
    }
}
