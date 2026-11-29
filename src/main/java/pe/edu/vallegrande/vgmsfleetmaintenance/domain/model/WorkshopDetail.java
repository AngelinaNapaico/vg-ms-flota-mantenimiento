package pe.edu.vallegrande.vgmsfleetmaintenance.domain.model;

import lombok.Getter;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderValidationLimits;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/**
 * Domain entity representing external mechanical workshop assignment details.
 * Enforces mandatory workshop naming on assignment and exact monetary
 * precision.
 */
@Getter
public class WorkshopDetail {

    public static final int MONETARY_SCALE = OrderValidationLimits.MONETARY_SCALE;
    public static final BigDecimal MIN_COST = new BigDecimal(OrderValidationLimits.MIN_COST_TEXT);
    public static final BigDecimal MAX_COST = new BigDecimal(OrderValidationLimits.MAX_COST_TEXT);

    private String workshopName;
    private String workshopRuc;
    private String mechanicInCharge;
    private String contactPhone;
    private String workshopAddress;
    private BigDecimal estimatedCost;
    private BigDecimal finalCost;
    private Instant estimatedDeliveryDate;
    private String initialDiagnosis;

    private WorkshopDetail(
            String workshopName,
            String workshopRuc,
            String mechanicInCharge,
            String contactPhone,
            String workshopAddress,
            BigDecimal estimatedCost,
            BigDecimal finalCost,
            Instant estimatedDeliveryDate,
            String initialDiagnosis) {
        this.workshopName = workshopName;
        this.workshopRuc = workshopRuc;
        this.mechanicInCharge = mechanicInCharge;
        this.contactPhone = contactPhone;
        this.workshopAddress = workshopAddress;
        this.estimatedCost = normalizeCost(estimatedCost, "Estimated cost");
        this.finalCost = normalizeCost(finalCost, "Final cost");
        this.estimatedDeliveryDate = estimatedDeliveryDate;
        this.initialDiagnosis = initialDiagnosis;
    }

    public static WorkshopDetail create(
            String workshopName,
            String workshopRuc,
            String mechanicInCharge,
            String contactPhone,
            String workshopAddress,
            BigDecimal estimatedCost,
            BigDecimal finalCost,
            Instant estimatedDeliveryDate,
            String initialDiagnosis) {
        if (workshopName == null || workshopName.trim().isEmpty()) {
            throw new DomainException("Workshop name is required to assign a workshop");
        }
        return new WorkshopDetail(
                workshopName.trim(),
                workshopRuc,
                mechanicInCharge,
                contactPhone,
                workshopAddress,
                estimatedCost,
                finalCost,
                estimatedDeliveryDate,
                initialDiagnosis);
    }

    public static WorkshopDetail partialUpdate(
            String workshopName,
            String workshopRuc,
            String mechanicInCharge,
            String contactPhone,
            String workshopAddress,
            BigDecimal estimatedCost,
            BigDecimal finalCost,
            Instant estimatedDeliveryDate,
            String initialDiagnosis) {
        String normalizedName = (workshopName != null && !workshopName.trim().isEmpty())
                ? workshopName.trim()
                : null;
        return new WorkshopDetail(
                normalizedName,
                workshopRuc,
                mechanicInCharge,
                contactPhone,
                workshopAddress,
                estimatedCost,
                finalCost,
                estimatedDeliveryDate,
                initialDiagnosis);
    }

    public static WorkshopDetail rehydrate(
            String workshopName,
            String workshopRuc,
            String mechanicInCharge,
            String contactPhone,
            String workshopAddress,
            BigDecimal estimatedCost,
            BigDecimal finalCost,
            Instant estimatedDeliveryDate,
            String initialDiagnosis) {
        return new WorkshopDetail(
                workshopName,
                workshopRuc,
                mechanicInCharge,
                contactPhone,
                workshopAddress,
                estimatedCost,
                finalCost,
                estimatedDeliveryDate,
                initialDiagnosis);
    }

    void applyUpdatesFrom(WorkshopDetail updates) {
        if (updates == null) {
            return;
        }
        if (updates.workshopName != null && !updates.workshopName.isBlank()) {
            this.workshopName = updates.workshopName;
        }
        if (updates.workshopRuc != null) {
            this.workshopRuc = updates.workshopRuc;
        }
        if (updates.mechanicInCharge != null) {
            this.mechanicInCharge = updates.mechanicInCharge;
        }
        if (updates.contactPhone != null) {
            this.contactPhone = updates.contactPhone;
        }
        if (updates.workshopAddress != null) {
            this.workshopAddress = updates.workshopAddress;
        }
        if (updates.estimatedCost != null) {
            this.estimatedCost = normalizeCost(updates.estimatedCost, "Estimated cost");
        }
        if (updates.finalCost != null) {
            this.finalCost = normalizeCost(updates.finalCost, "Final cost");
        }
        if (updates.estimatedDeliveryDate != null) {
            this.estimatedDeliveryDate = updates.estimatedDeliveryDate;
        }
        if (updates.initialDiagnosis != null) {
            this.initialDiagnosis = updates.initialDiagnosis;
        }
    }

    public static BigDecimal normalizeCost(BigDecimal amount, String fieldLabel) {
        if (amount == null) {
            return null;
        }
        if (amount.stripTrailingZeros().scale() > MONETARY_SCALE) {
            throw new DomainException(fieldLabel + " cannot have more than " + MONETARY_SCALE + " decimal places");
        }
        if (amount.compareTo(MIN_COST) < 0 || amount.compareTo(MAX_COST) > 0) {
            throw new DomainException(fieldLabel + " must be between "
                    + MIN_COST.toPlainString() + " and " + MAX_COST.toPlainString());
        }
        return amount.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
    }
}
