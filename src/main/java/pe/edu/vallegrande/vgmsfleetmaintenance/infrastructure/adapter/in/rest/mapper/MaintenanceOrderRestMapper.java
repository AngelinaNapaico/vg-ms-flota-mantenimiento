package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.mapper;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.TechnicalDischargeReport;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.WorkshopDetail;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderUpdateDetails;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request.AssignWorkshopRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request.CreateMaintenanceOrderRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request.TechnicalDischargeRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.request.UpdateMaintenanceOrderRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.MaintenanceOrderDetailResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.MaintenanceOrderResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.TechnicalDischargeResponse;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response.WorkshopDetailResponse;

import java.time.Instant;

/**
 * REST mapper translating between domain models and API contract DTOs.
 */
public final class MaintenanceOrderRestMapper {

    private MaintenanceOrderRestMapper() {
    }

    public static MaintenanceOrderResponse toResponse(MaintenanceOrder order) {
        if (order == null) {
            return null;
        }
        return MaintenanceOrderResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .resourceId(order.getResourceId())
                .resourcePlate(order.getResourcePlate())
                .entityId(order.getEntityId())
                .reportedByDni(order.getReportedByDni())
                .maintenanceType(order.getMaintenanceType())
                .orderStatus(order.getOrderStatus())
                .priority(order.getPriority())
                .failureReason(order.getFailureReason())
                .reportedMileage(order.getReportedMileage())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .status(order.getStatus())
                .build();
    }

    public static MaintenanceOrderDetailResponse toDetailResponse(MaintenanceOrder order) {
        if (order == null) {
            return null;
        }
        return MaintenanceOrderDetailResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .resourceId(order.getResourceId())
                .resourcePlate(order.getResourcePlate())
                .entityId(order.getEntityId())
                .reportedByDni(order.getReportedByDni())
                .incidentId(order.getIncidentId())
                .maintenanceType(order.getMaintenanceType())
                .orderStatus(order.getOrderStatus())
                .priority(order.getPriority())
                .failureReason(order.getFailureReason())
                .reportedMileage(order.getReportedMileage())
                .workshopDetail(toWorkshopDetailResponse(order.getWorkshopDetail()))
                .technicalDischargeReport(toTechnicalDischargeResponse(order.getTechnicalDischargeReport()))
                .remarks(order.getRemarks())
                .status(order.getStatus())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    public static WorkshopDetailResponse toWorkshopDetailResponse(WorkshopDetail detail) {
        if (detail == null) {
            return null;
        }
        return WorkshopDetailResponse.builder()
                .workshopName(detail.getWorkshopName())
                .workshopRuc(detail.getWorkshopRuc())
                .mechanicInCharge(detail.getMechanicInCharge())
                .contactPhone(detail.getContactPhone())
                .workshopAddress(detail.getWorkshopAddress())
                .estimatedCost(detail.getEstimatedCost())
                .finalCost(detail.getFinalCost())
                .estimatedDeliveryDate(detail.getEstimatedDeliveryDate())
                .initialDiagnosis(detail.getInitialDiagnosis())
                .build();
    }

    public static TechnicalDischargeResponse toTechnicalDischargeResponse(TechnicalDischargeReport report) {
        if (report == null) {
            return null;
        }
        return TechnicalDischargeResponse.builder()
                .technicalVerdict(report.getTechnicalVerdict())
                .testsPerformed(report.getTestsPerformed())
                .exitMileage(report.getExitMileage())
                .dischargeDate(report.getDischargeDate())
                .approvedByDni(report.getApprovedByDni())
                .remarks(report.getRemarks())
                .mediaUrl(report.getMediaUrl())
                .build();
    }

    public static MaintenanceOrder toDomain(CreateMaintenanceOrderRequest request) {
        if (request == null) {
            return null;
        }
        return MaintenanceOrder.create(
                null,
                request.getResourceId(),
                request.getResourcePlate(),
                request.getEntityId(),
                null,
                request.getIncidentId(),
                request.getMaintenanceType(),
                request.getPriority(),
                request.getFailureReason(),
                request.getReportedMileage(),
                request.getRemarks());
    }

    public static OrderUpdateDetails toUpdateDetails(UpdateMaintenanceOrderRequest request) {
        if (request == null) {
            return null;
        }
        WorkshopDetail workshop = request.getWorkshopDetail() != null
                ? toPartialWorkshopDomain(request.getWorkshopDetail())
                : null;
        return new OrderUpdateDetails(
                request.getFailureReason(),
                request.getReportedMileage(),
                request.getPriority(),
                request.getRemarks(),
                request.getIncidentId(),
                workshop);
    }

    public static WorkshopDetail toDomain(AssignWorkshopRequest request) {
        if (request == null) {
            return null;
        }
        return WorkshopDetail.create(
                request.getWorkshopName(),
                request.getWorkshopRuc(),
                request.getMechanicInCharge(),
                request.getContactPhone(),
                request.getWorkshopAddress(),
                request.getEstimatedCost(),
                null,
                request.getEstimatedDeliveryDate(),
                request.getInitialDiagnosis());
    }

    public static TechnicalDischargeReport toDomain(TechnicalDischargeRequest request) {
        if (request == null) {
            return null;
        }
        return TechnicalDischargeReport.create(
                request.getTechnicalVerdict(),
                request.getTestsPerformed(),
                request.getExitMileage(),
                Instant.now(),
                null,
                request.getRemarks(),
                null);
    }

    private static WorkshopDetail toPartialWorkshopDomain(AssignWorkshopRequest request) {
        return WorkshopDetail.partialUpdate(
                request.getWorkshopName(),
                request.getWorkshopRuc(),
                request.getMechanicInCharge(),
                request.getContactPhone(),
                request.getWorkshopAddress(),
                request.getEstimatedCost(),
                null,
                request.getEstimatedDeliveryDate(),
                request.getInitialDiagnosis());
    }
}
