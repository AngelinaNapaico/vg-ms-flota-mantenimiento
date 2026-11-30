package pe.edu.vallegrande.vgmsfleetmaintenance.domain.model;

import lombok.Getter;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.MaintenanceType;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderStatus;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderUpdateDetails;

import java.time.Instant;

/**
 * Aggregate root representing a fleet maintenance order and its operational
 * lifecycle.
 * Protects creation invariants and enforces explicit state transitions without
 * public setters.
 */
@Getter
public class MaintenanceOrder {

    private String id;
    private String orderCode;
    private final String resourceId;
    private final String resourcePlate;
    private String entityId;
    private String reportedByDni;
    private String incidentId;

    private final MaintenanceType maintenanceType;
    private OrderStatus orderStatus;
    private OrderPriority priority;

    private String failureReason;
    private Integer reportedMileage;

    private WorkshopDetail workshopDetail;
    private TechnicalDischargeReport technicalDischargeReport;

    private String remarks;
    private String status;
    private Boolean active;
    private Long version;

    private Instant createdAt;
    private Instant updatedAt;

    private MaintenanceOrder(
            String id,
            String orderCode,
            String resourceId,
            String resourcePlate,
            String entityId,
            String reportedByDni,
            String incidentId,
            MaintenanceType maintenanceType,
            OrderStatus orderStatus,
            OrderPriority priority,
            String failureReason,
            Integer reportedMileage,
            WorkshopDetail workshopDetail,
            TechnicalDischargeReport technicalDischargeReport,
            String remarks,
            String status,
            Boolean active,
            Long version,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.orderCode = orderCode;
        this.resourceId = resourceId;
        this.resourcePlate = resourcePlate;
        this.entityId = entityId;
        this.reportedByDni = reportedByDni;
        this.incidentId = incidentId;
        this.maintenanceType = maintenanceType;
        this.orderStatus = orderStatus;
        this.priority = priority;
        this.failureReason = failureReason;
        this.reportedMileage = reportedMileage;
        this.workshopDetail = workshopDetail;
        this.technicalDischargeReport = technicalDischargeReport;
        this.remarks = remarks;
        this.status = status;
        this.active = active;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static MaintenanceOrder create(
            String orderCode,
            String resourceId,
            String resourcePlate,
            String entityId,
            String reportedByDni,
            String incidentId,
            MaintenanceType maintenanceType,
            OrderPriority priority,
            String failureReason,
            Integer reportedMileage,
            String remarks) {
        if (resourceId == null || resourceId.trim().isEmpty()) {
            throw new DomainException("Resource identifier is mandatory");
        }
        if (resourcePlate == null || resourcePlate.trim().isEmpty()) {
            throw new DomainException("Resource plate is mandatory");
        }
        if (failureReason == null || failureReason.trim().isEmpty()) {
            throw new DomainException("Failure reason or maintenance requirement is mandatory");
        }
        if (reportedMileage != null && reportedMileage < 0) {
            throw new DomainException("Reported mileage cannot be negative");
        }
        Instant now = Instant.now();
        return new MaintenanceOrder(
                null,
                orderCode,
                resourceId.trim(),
                resourcePlate != null ? resourcePlate.trim() : null,
                entityId != null && !entityId.isBlank() ? entityId.trim() : null,
                reportedByDni != null && !reportedByDni.isBlank() ? reportedByDni.trim() : null,
                incidentId,
                maintenanceType != null ? maintenanceType : MaintenanceType.CORRECTIVE,
                OrderStatus.REGISTERED,
                priority != null ? priority : OrderPriority.MEDIUM,
                failureReason.trim(),
                reportedMileage,
                null,
                null,
                remarks,
                OrderValidationLimits.ACTIVE_RECORD_STATUS,
                Boolean.TRUE,
                null,
                now,
                now);
    }

    public static MaintenanceOrder rehydrate(
            String id,
            String orderCode,
            String resourceId,
            String resourcePlate,
            String entityId,
            String reportedByDni,
            String incidentId,
            MaintenanceType maintenanceType,
            OrderStatus orderStatus,
            OrderPriority priority,
            String failureReason,
            Integer reportedMileage,
            WorkshopDetail workshopDetail,
            TechnicalDischargeReport technicalDischargeReport,
            String remarks,
            String status,
            Boolean active,
            Long version,
            Instant createdAt,
            Instant updatedAt) {
        return new MaintenanceOrder(
                id,
                orderCode,
                resourceId,
                resourcePlate,
                entityId,
                reportedByDni,
                incidentId,
                maintenanceType,
                orderStatus,
                priority,
                failureReason,
                reportedMileage,
                workshopDetail,
                technicalDischargeReport,
                remarks,
                status,
                active,
                version,
                createdAt,
                updatedAt);
    }

    public void initializeRegistration(String assignedOrderCode, String effectiveEntityId, String reporterActor) {
        if (assignedOrderCode == null || assignedOrderCode.isBlank()) {
            throw new DomainException("Generated order code is mandatory");
        }
        if (effectiveEntityId == null || effectiveEntityId.isBlank()) {
            throw new DomainException("Owning entity identifier is mandatory");
        }
        if (reporterActor == null || reporterActor.isBlank()) {
            throw new DomainException("Authenticated reporter identity is mandatory");
        }
        Instant now = Instant.now();
        this.orderCode = assignedOrderCode.trim();
        this.entityId = effectiveEntityId.trim();
        this.reportedByDni = reporterActor.trim();
        this.orderStatus = OrderStatus.REGISTERED;
        this.status = OrderValidationLimits.ACTIVE_RECORD_STATUS;
        this.active = Boolean.TRUE;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void assignTenantScope(String effectiveEntityId, String reporterActor) {
        this.entityId = effectiveEntityId != null && !effectiveEntityId.isBlank() ? effectiveEntityId.trim()
                : this.entityId;
        this.reportedByDni = reporterActor != null && !reporterActor.isBlank() ? reporterActor.trim()
                : this.reportedByDni;
    }

    public void assignWorkshop(WorkshopDetail detail) {
        if (detail == null || detail.getWorkshopName() == null || detail.getWorkshopName().isBlank()) {
            throw new DomainException("Workshop details with a valid workshop name are required");
        }
        if (isTerminalStatus()) {
            throw new DomainException("Cannot assign a workshop to a closed maintenance order");
        }
        this.workshopDetail = detail;
        this.orderStatus = OrderStatus.IN_DIAGNOSIS;
        this.updatedAt = Instant.now();
    }

    public void startRepair() {
        if (this.workshopDetail == null) {
            throw new DomainException("Cannot start repair before assigning a mechanical workshop");
        }
        if (this.orderStatus != OrderStatus.IN_DIAGNOSIS) {
            throw new DomainException("Repair can only start when the maintenance order is in diagnosis");
        }
        this.orderStatus = OrderStatus.IN_WORKSHOP;
        this.updatedAt = Instant.now();
    }

    public void passToQualityControl() {
        if (this.orderStatus != OrderStatus.IN_WORKSHOP) {
            throw new DomainException("Only orders currently in workshop repair can transition to quality control");
        }
        this.orderStatus = OrderStatus.IN_QUALITY_CONTROL;
        this.updatedAt = Instant.now();
    }

    public void issueTechnicalDischarge(TechnicalDischargeReport report) {
        issueTechnicalDischarge(report, null);
    }

    public void issueTechnicalDischarge(TechnicalDischargeReport report, String approverActor) {
        if (report == null) {
            throw new DomainException("Technical discharge report is required to complete a maintenance order");
        }
        if (isTerminalStatus()) {
            throw new DomainException("Maintenance order is already closed");
        }
        this.technicalDischargeReport = approverActor != null ? report.withApprovedBy(approverActor) : report;
        this.orderStatus = OrderStatus.COMPLETED;
        this.active = Boolean.FALSE;
        this.updatedAt = Instant.now();
    }

    public void cancel(String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new DomainException("Cancellation reason is mandatory");
        }
        if (this.orderStatus == OrderStatus.COMPLETED) {
            throw new DomainException("Cannot cancel a maintenance order that has already been completed");
        }
        this.orderStatus = OrderStatus.CANCELLED;
        this.status = OrderValidationLimits.INACTIVE_RECORD_STATUS;
        this.active = Boolean.FALSE;
        this.remarks = (this.remarks != null ? this.remarks + " | " : "") + "Cancelled: " + reason.trim();
        this.updatedAt = Instant.now();
    }

    public void updateDetails(OrderUpdateDetails details) {
        if (details == null) {
            throw new DomainException("Update details are required");
        }
        if (isTerminalStatus()) {
            throw new DomainException("Cannot modify a closed maintenance order");
        }

        // Intake fields remain editable only prior to workshop diagnosis so historical
        // intake records stay immutable.
        if (this.orderStatus == OrderStatus.REGISTERED) {
            applyRegisteredStageUpdates(details);
        }

        if (details.remarks() != null) {
            this.remarks = details.remarks();
        }

        if (details.workshopDetail() != null) {
            applyWorkshopUpdates(details.workshopDetail());
        }

        this.updatedAt = Instant.now();
    }

    private void applyRegisteredStageUpdates(OrderUpdateDetails details) {
        if (details.failureReason() != null && !details.failureReason().trim().isEmpty()) {
            this.failureReason = details.failureReason().trim();
        }
        if (details.reportedMileage() != null) {
            if (details.reportedMileage() < 0) {
                throw new DomainException("Reported mileage cannot be negative");
            }
            this.reportedMileage = details.reportedMileage();
        }
        if (details.priority() != null) {
            this.priority = details.priority();
        }
        if (details.incidentId() != null) {
            this.incidentId = details.incidentId();
        }
    }

    private void applyWorkshopUpdates(WorkshopDetail updates) {
        if (this.workshopDetail == null) {
            if (updates.getWorkshopName() == null || updates.getWorkshopName().isBlank()) {
                throw new DomainException("Workshop name is required when initializing workshop details");
            }
            this.workshopDetail = updates;
            return;
        }
        this.workshopDetail.applyUpdatesFrom(updates);
    }

    private boolean isTerminalStatus() {
        return this.orderStatus == OrderStatus.COMPLETED || this.orderStatus == OrderStatus.CANCELLED;
    }
}
