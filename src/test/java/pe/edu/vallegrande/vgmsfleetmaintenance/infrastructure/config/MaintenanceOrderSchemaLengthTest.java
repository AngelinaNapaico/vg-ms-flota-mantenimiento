package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import pe.edu.vallegrande.vgmsfleetmaintenance.domain.model.OrderValidationLimits;
import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb.MaintenanceOrderSchemaPersistenceAdapter;

class MaintenanceOrderSchemaLengthTest {

    @Test
    void appliesApplicationLengthLimitsToPersistedTextFields() {
        Document schema = MaintenanceOrderSchemaPersistenceAdapter.buildMaintenanceOrdersSchema();
        Document properties = schema.get("properties", Document.class);
        Document workshop = properties.get("workshopDetail", Document.class);
        Document workshopProperties = workshop.get("properties", Document.class);
        Document discharge = properties.get("technicalDischargeReport", Document.class);
        Document dischargeProperties = discharge.get("properties", Document.class);

        assertEquals(OrderValidationLimits.MAX_DESCRIPTION_LENGTH,
                properties.get("failureReason", Document.class).getInteger("maxLength"));
        assertEquals(OrderValidationLimits.MAX_CANCELLED_REMARKS_LENGTH,
                properties.get("remarks", Document.class).getInteger("maxLength"));
        assertEquals(OrderValidationLimits.MAX_DESCRIPTION_LENGTH,
                dischargeProperties.get("remarks", Document.class).getInteger("maxLength"));
        assertEquals(OrderValidationLimits.MAX_DESCRIPTION_LENGTH,
                workshopProperties.get("initialDiagnosis", Document.class).getInteger("maxLength"));
    }
}
