package pe.edu.vallegrande.vgmsfleetmaintenance.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.TechnicalDischargeReport;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.WorkshopDetail;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.MaintenanceType;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderStatus;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderUpdateDetails;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

class MaintenanceOrderTest {

    @Test
    @DisplayName("Should create maintenance order with initial status REGISTERED and Instant timestamps")
    void shouldCreateOrderCorrectly() {
        MaintenanceOrder order = MaintenanceOrder.create(
                "ORD-2026-TEST01",
                "rec-001",
                "EUA-123",
                "ent-policia-01",
                "44556677",
                "inc-009",
                MaintenanceType.CORRECTIVE_ACCIDENT,
                OrderPriority.HIGH,
                "Frontal collision during pursuit",
                45000,
                "Requires insurance assessment");

        assertNotNull(order);
        assertEquals("ORD-2026-TEST01", order.getOrderCode());
        assertEquals("rec-001", order.getResourceId());
        assertEquals("EUA-123", order.getResourcePlate());
        assertEquals(OrderStatus.REGISTERED, order.getOrderStatus());
        assertEquals(MaintenanceType.CORRECTIVE_ACCIDENT, order.getMaintenanceType());
        assertTrue(Boolean.TRUE.equals(order.getActive()));
        assertNotNull(order.getCreatedAt());
        assertNotNull(order.getUpdatedAt());
    }

    @Test
    @DisplayName("Should fail invariants when creating order, workshop detail, or technical discharge report")
    void shouldFailInvariantValidation() {
        assertThrows(DomainException.class,
                () -> MaintenanceOrder.create("ORD-1", "", "ABC-123", "ent-1", "123", null,
                        MaintenanceType.PREVENTIVE, OrderPriority.MEDIUM, "Failure", 1000, null));

        assertThrows(DomainException.class,
                () -> MaintenanceOrder.create("ORD-1", "rec-1", "ABC-123", "ent-1", "123", null,
                        MaintenanceType.PREVENTIVE, OrderPriority.MEDIUM, "", 1000, null));

        assertThrows(DomainException.class,
                () -> MaintenanceOrder.create("ORD-1", "rec-1", "ABC-123", "ent-1", "123", null,
                        MaintenanceType.PREVENTIVE, OrderPriority.MEDIUM, "Failure", -10, null));

        assertThrows(DomainException.class,
                () -> WorkshopDetail.create("   ", "20123456789", null, null, null,
                        null, null, null, null));

        assertThrows(DomainException.class,
                () -> TechnicalDischargeReport.create("", null, 100, Instant.now(), null, null, null));

        assertThrows(DomainException.class,
                () -> TechnicalDischargeReport.create("Approved", null, -1, Instant.now(), null, null, null));
    }

    @Test
    @DisplayName("Should transit lifecycle: REGISTERED -> IN_DIAGNOSIS -> IN_WORKSHOP -> IN_QUALITY_CONTROL -> COMPLETED")
    void shouldCompleteLifecycleSuccessfully() {
        MaintenanceOrder order = MaintenanceOrder.create(
                "ORD-2026-FLOW",
                "rec-amb-01",
                "AMB-999",
                "ent-hospital-01",
                "77889900",
                null,
                MaintenanceType.PREVENTIVE,
                OrderPriority.MEDIUM,
                "Scheduled 50,000 km maintenance",
                50000,
                null);

        WorkshopDetail workshop = WorkshopDetail.create(
                "Taller Central Canete",
                "20123456789",
                "Carlos Mendoza",
                null,
                null,
                new BigDecimal("1200.00"),
                null,
                Instant.now().plus(3, ChronoUnit.DAYS),
                "Brake pad and oil replacement");
        order.assignWorkshop(workshop);
        assertEquals(OrderStatus.IN_DIAGNOSIS, order.getOrderStatus());

        order.startRepair();
        assertEquals(OrderStatus.IN_WORKSHOP, order.getOrderStatus());

        order.passToQualityControl();
        assertEquals(OrderStatus.IN_QUALITY_CONTROL, order.getOrderStatus());

        TechnicalDischargeReport report = TechnicalDischargeReport.create(
                "APTO - Brake and engine tests passed",
                "Dry braking, suspension and ECU scan",
                50010,
                Instant.now(),
                "11223344",
                "Ready for patrol",
                "https://res.cloudinary.com/vallegrande/image/upload/v1234/acta-prueba.pdf");
        order.issueTechnicalDischarge(report);

        assertEquals(OrderStatus.COMPLETED, order.getOrderStatus());
        assertFalse(Boolean.TRUE.equals(order.getActive()));
        assertNotNull(order.getTechnicalDischargeReport());
    }

    @Test
    @DisplayName("Should not start repair without workshop assigned")
    void shouldNotStartRepairWithoutWorkshop() {
        MaintenanceOrder order = MaintenanceOrder.create(
                "ORD-2026-ERR",
                "rec-01",
                "XYZ-123",
                "ent-01",
                "12345678",
                null,
                MaintenanceType.PREVENTIVE,
                OrderPriority.LOW,
                "Minor defect",
                100,
                null);

        assertThrows(DomainException.class, order::startRepair);
    }

    @Test
    @DisplayName("Should update editable details successfully when order is active")
    void shouldUpdateDetailsSuccessfully() {
        MaintenanceOrder order = MaintenanceOrder.create(
                "ORD-2026-UPD",
                "rec-01",
                "XYZ-123",
                "ent-01",
                "12345678",
                null,
                MaintenanceType.PREVENTIVE,
                OrderPriority.LOW,
                "Initial defect",
                100,
                null);

        order.updateDetails(new OrderUpdateDetails(
                "Updated brake defect",
                150,
                OrderPriority.CRITICAL,
                "New remark",
                "INC-001"));

        assertEquals("Updated brake defect", order.getFailureReason());
        assertEquals(150, order.getReportedMileage());
        assertEquals(OrderPriority.CRITICAL, order.getPriority());
        assertEquals("New remark", order.getRemarks());
        assertEquals("INC-001", order.getIncidentId());
    }

    @Test
    @DisplayName("Should fail updating details if order is cancelled")
    void shouldFailUpdatingDetailsWhenCancelled() {
        MaintenanceOrder order = MaintenanceOrder.create(
                "ORD-2026-UPD",
                "rec-01",
                "XYZ-123",
                "ent-01",
                "12345678",
                null,
                MaintenanceType.PREVENTIVE,
                OrderPriority.LOW,
                "Initial defect",
                100,
                null);
        order.cancel("Registration error");

        assertThrows(DomainException.class,
                () -> order.updateDetails(new OrderUpdateDetails("New reason", 200, OrderPriority.HIGH, null, null)));
    }

    @Test
    @DisplayName("Should update workshop details without rewinding status")
    void shouldUpdateWorkshopDetailsWithoutRewindingStatus() {
        MaintenanceOrder order = MaintenanceOrder.create(
                "ORD-2026-WK",
                "rec-01",
                "XYZ-123",
                "ent-01",
                "12345678",
                null,
                MaintenanceType.CORRECTIVE,
                OrderPriority.MEDIUM,
                "Clutch failure",
                500,
                null);

        WorkshopDetail initialWorkshop = WorkshopDetail.create(
                "Original Workshop", null, "Former Mechanic", null, null, null, null, null, null);
        order.assignWorkshop(initialWorkshop);
        order.startRepair();

        assertEquals(OrderStatus.IN_WORKSHOP, order.getOrderStatus());

        WorkshopDetail updatedWorkshop = WorkshopDetail.partialUpdate(
                "Original Workshop", null, "Carlos Mechanic", "999888777", null, null, null, null, null);

        order.updateDetails(new OrderUpdateDetails(
                "Clutch and gearbox", 500, OrderPriority.HIGH, "Adjustment", null, updatedWorkshop));

        assertEquals(OrderStatus.IN_WORKSHOP, order.getOrderStatus());
        assertEquals("Carlos Mechanic", order.getWorkshopDetail().getMechanicInCharge());
        assertEquals("999888777", order.getWorkshopDetail().getContactPhone());
        assertEquals("Clutch failure", order.getFailureReason());
        assertEquals(OrderPriority.MEDIUM, order.getPriority());
        assertEquals("Adjustment", order.getRemarks());
    }

    @Test
    @DisplayName("Should normalize workshop monetary precision to 2 decimals and reject out-of-range values")
    void shouldEnforceWorkshopMonetaryPrecisionAndBounds() {
        MaintenanceOrder order = MaintenanceOrder.create(
                "ORD-2026-COST",
                "rec-01",
                "XYZ-123",
                "ent-01",
                "12345678",
                null,
                MaintenanceType.CORRECTIVE,
                OrderPriority.MEDIUM,
                "Suspension repair",
                500,
                null);

        WorkshopDetail validWorkshop = WorkshopDetail.create(
                "Central Workshop", null, null, null, null,
                new BigDecimal("1250"), new BigDecimal("1275.5"), null, null);
        order.assignWorkshop(validWorkshop);

        assertEquals(new BigDecimal("1250.00"), order.getWorkshopDetail().getEstimatedCost());
        assertEquals(new BigDecimal("1275.50"), order.getWorkshopDetail().getFinalCost());

        assertThrows(DomainException.class,
                () -> WorkshopDetail.normalizeCost(new BigDecimal("10.123"), "Estimated cost"));
        DomainException rangeException = assertThrows(DomainException.class,
                () -> WorkshopDetail.normalizeCost(new BigDecimal("100000000.00"), "Estimated cost"));
        assertEquals("Estimated cost must be between 0.00 and 99999999.99", rangeException.getMessage());
        assertThrows(DomainException.class,
                () -> WorkshopDetail.normalizeCost(new BigDecimal("-1.00"), "Final cost"));
    }
}
