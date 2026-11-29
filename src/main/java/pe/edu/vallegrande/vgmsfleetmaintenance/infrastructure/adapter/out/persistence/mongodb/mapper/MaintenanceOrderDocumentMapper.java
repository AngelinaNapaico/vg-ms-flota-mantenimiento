package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.mapper;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.TechnicalDischargeReport;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.WorkshopDetail;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.MaintenanceType;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderStatus;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.OrderValidationLimits;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document.MaintenanceOrderDocument;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document.TechnicalDischargeReportDocument;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.document.WorkshopDetailDocument;

/**
 * Bidirectional mapper between pure domain models and MongoDB persistence
 * documents.
 */
public final class MaintenanceOrderDocumentMapper {

    private MaintenanceOrderDocumentMapper() {
    }

    public static MaintenanceOrder toDomain(MaintenanceOrderDocument document) {
        if (document == null) {
            return null;
        }
        return MaintenanceOrder.rehydrate(
                document.getId(),
                document.getOrderCode(),
                document.getResourceId(),
                document.getResourcePlate(),
                document.getEntityId(),
                document.getReportedByDni(),
                document.getIncidentId(),
                parseMaintenanceType(document.getMaintenanceType()),
                parseOrderStatus(document.getOrderStatus()),
                parseOrderPriority(document.getPriority()),
                document.getFailureReason(),
                document.getReportedMileage(),
                toDomain(document.getWorkshopDetail()),
                toDomain(document.getTechnicalDischargeReport()),
                document.getRemarks(),
                document.getStatus(),
                document.getActive(),
                document.getVersion(),
                document.getCreatedAt(),
                document.getUpdatedAt());
    }

    public static MaintenanceOrderDocument toDocument(MaintenanceOrder order) {
        if (order == null) {
            return null;
        }
        return MaintenanceOrderDocument.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .resourceId(order.getResourceId())
                .resourcePlate(order.getResourcePlate())
                .entityId(order.getEntityId())
                .reportedByDni(order.getReportedByDni())
                .incidentId(order.getIncidentId())
                .maintenanceType(order.getMaintenanceType() != null ? order.getMaintenanceType().name() : null)
                .orderStatus(order.getOrderStatus() != null ? order.getOrderStatus().name() : null)
                .priority(order.getPriority() != null ? order.getPriority().name() : null)
                .failureReason(order.getFailureReason())
                .reportedMileage(order.getReportedMileage())
                .workshopDetail(toDocument(order.getWorkshopDetail()))
                .technicalDischargeReport(toDocument(order.getTechnicalDischargeReport()))
                .remarks(order.getRemarks())
                .status(order.getStatus())
                .active(resolveActiveFlag(order))
                .version(order.getVersion())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    public static WorkshopDetail toDomain(WorkshopDetailDocument document) {
        if (document == null) {
            return null;
        }
        return WorkshopDetail.rehydrate(
                document.getWorkshopName(),
                document.getWorkshopRuc(),
                document.getMechanicInCharge(),
                document.getContactPhone(),
                document.getWorkshopAddress(),
                document.getEstimatedCost(),
                document.getFinalCost(),
                document.getEstimatedDeliveryDate(),
                document.getInitialDiagnosis());
    }

    public static WorkshopDetailDocument toDocument(WorkshopDetail domain) {
        if (domain == null) {
            return null;
        }
        return WorkshopDetailDocument.builder()
                .workshopName(domain.getWorkshopName())
                .workshopRuc(domain.getWorkshopRuc())
                .mechanicInCharge(domain.getMechanicInCharge())
                .contactPhone(domain.getContactPhone())
                .workshopAddress(domain.getWorkshopAddress())
                .estimatedCost(WorkshopDetail.normalizeCost(domain.getEstimatedCost(), "Estimated cost"))
                .finalCost(WorkshopDetail.normalizeCost(domain.getFinalCost(), "Final cost"))
                .estimatedDeliveryDate(domain.getEstimatedDeliveryDate())
                .initialDiagnosis(domain.getInitialDiagnosis())
                .build();
    }

    public static TechnicalDischargeReport toDomain(TechnicalDischargeReportDocument document) {
        if (document == null) {
            return null;
        }
        return TechnicalDischargeReport.rehydrate(
                document.getTechnicalVerdict(),
                document.getTestsPerformed(),
                document.getExitMileage(),
                document.getDischargeDate(),
                document.getApprovedByDni(),
                document.getRemarks(),
                document.getMediaUrl());
    }

    public static TechnicalDischargeReportDocument toDocument(TechnicalDischargeReport domain) {
        if (domain == null) {
            return null;
        }
        return TechnicalDischargeReportDocument.builder()
                .technicalVerdict(domain.getTechnicalVerdict())
                .testsPerformed(domain.getTestsPerformed())
                .exitMileage(domain.getExitMileage())
                .dischargeDate(domain.getDischargeDate())
                .approvedByDni(domain.getApprovedByDni())
                .remarks(domain.getRemarks())
                .mediaUrl(domain.getMediaUrl())
                .build();
    }

    private static Boolean resolveActiveFlag(MaintenanceOrder order) {
        if (order.getOrderStatus() == OrderStatus.COMPLETED
                || order.getOrderStatus() == OrderStatus.CANCELLED
                || OrderValidationLimits.INACTIVE_RECORD_STATUS.equalsIgnoreCase(order.getStatus())) {
            return Boolean.FALSE;
        }
        return order.getActive() != null ? order.getActive() : Boolean.TRUE;
    }

    private static MaintenanceType parseMaintenanceType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return switch (raw) {
            case "PREVENTIVE", "PREVENTIVO" -> MaintenanceType.PREVENTIVE;
            case "CORRECTIVE", "CORRECTIVO" -> MaintenanceType.CORRECTIVE;
            case "CORRECTIVE_ACCIDENT", "CORRECTIVO_ACCIDENTE" -> MaintenanceType.CORRECTIVE_ACCIDENT;
            case "REGULATORY_INSPECTION", "STATUTORY_INSPECTION", "INSPECCION_REGLAMENTARIA" ->
                MaintenanceType.STATUTORY_INSPECTION;
            default -> throw new DomainException("Unsupported persisted maintenance type: " + raw);
        };
    }

    private static OrderStatus parseOrderStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return switch (raw) {
            case "REGISTERED", "REGISTRADA" -> OrderStatus.REGISTERED;
            case "IN_DIAGNOSIS", "EN_DIAGNOSTICO" -> OrderStatus.IN_DIAGNOSIS;
            case "IN_WORKSHOP", "IN_REPAIR", "EN_TALLER" -> OrderStatus.IN_WORKSHOP;
            case "QUALITY_CONTROL", "IN_QUALITY_CONTROL", "EN_CONTROL_CALIDAD" -> OrderStatus.IN_QUALITY_CONTROL;
            case "COMPLETED", "FINALIZADA" -> OrderStatus.COMPLETED;
            case "CANCELLED", "CANCELADA" -> OrderStatus.CANCELLED;
            default -> throw new DomainException("Unsupported persisted order status: " + raw);
        };
    }

    private static OrderPriority parseOrderPriority(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return switch (raw) {
            case "LOW", "BAJA" -> OrderPriority.LOW;
            case "MEDIUM", "MEDIA" -> OrderPriority.MEDIUM;
            case "HIGH", "ALTA" -> OrderPriority.HIGH;
            case "CRITICAL", "CRITICA" -> OrderPriority.CRITICAL;
            default -> throw new DomainException("Unsupported persisted order priority: " + raw);
        };
    }
}
