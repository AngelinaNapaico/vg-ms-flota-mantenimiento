package pe.edu.vallegrande.vgmsfleetmaintenance.domain;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception.DomainException;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.MaintenanceOrder;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.MaintenanceType;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.OrderPriority;

class MaintenanceOrderPlateValidationTest {

    @Test
    void rejectsNullResourcePlate() {
        DomainException error = assertThrows(DomainException.class, () -> createWithPlate(null));
        assertEquals("Resource plate is mandatory", error.getMessage());
    }

    @Test
    void rejectsBlankResourcePlate() {
        DomainException error = assertThrows(DomainException.class, () -> createWithPlate("  "));
        assertEquals("Resource plate is mandatory", error.getMessage());
    }

    private MaintenanceOrder createWithPlate(String plate) {
        return MaintenanceOrder.create(
                null, "resource-1", plate, "entity-1", "12345678", null,
                MaintenanceType.CORRECTIVE, OrderPriority.MEDIUM, "Engine failure",
                null, null);
    }
}
