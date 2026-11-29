package pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.WorkshopDetail;

/**
 * Immutable value object representing editable fields for an active maintenance order.
 */
public record OrderUpdateDetails(
        String failureReason,
        Integer reportedMileage,
        OrderPriority priority,
        String remarks,
        String incidentId,
        WorkshopDetail workshopDetail) {

    public OrderUpdateDetails(
            String failureReason,
            Integer reportedMileage,
            OrderPriority priority,
            String remarks,
            String incidentId) {
        this(failureReason, reportedMileage, priority, remarks, incidentId, null);
    }
}
