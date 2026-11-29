package pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.in;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.TechnicalDischargeReport;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.WorkshopDetail;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderStatus;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderUpdateDetails;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageRequest;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageResult;
import reactor.core.publisher.Mono;

/**
 * Inbound port defining bounded queries and lifecycle commands for fleet
 * maintenance orders.
 */
public interface MaintenanceOrderUseCase {

    Mono<PageResult<MaintenanceOrder>> findAll(PageRequest pageRequest);

    Mono<MaintenanceOrder> findById(String id);

    Mono<MaintenanceOrder> findByCode(String code, String entityId);

    Mono<PageResult<MaintenanceOrder>> findByResource(String resourceId, PageRequest pageRequest);

    Mono<PageResult<MaintenanceOrder>> findByEntity(String entityId, PageRequest pageRequest);

    Mono<PageResult<MaintenanceOrder>> findByStatus(OrderStatus status, PageRequest pageRequest);

    Mono<MaintenanceOrder> create(MaintenanceOrder order);

    Mono<MaintenanceOrder> create(MaintenanceOrder order, String token);

    Mono<MaintenanceOrder> update(String id, OrderUpdateDetails updateDetails);

    Mono<MaintenanceOrder> assignWorkshop(String id, WorkshopDetail workshop);

    Mono<MaintenanceOrder> startRepair(String id);

    Mono<MaintenanceOrder> passToQualityControl(String id);

    Mono<MaintenanceOrder> issueTechnicalDischarge(String id, TechnicalDischargeReport dischargeReport);

    Mono<MaintenanceOrder> issueTechnicalDischarge(String id, TechnicalDischargeReport dischargeReport, String token);

    Mono<MaintenanceOrder> cancel(String id, String reason, String remarks);

    Mono<MaintenanceOrder> cancel(String id, String reason, String remarks, String token);
}
