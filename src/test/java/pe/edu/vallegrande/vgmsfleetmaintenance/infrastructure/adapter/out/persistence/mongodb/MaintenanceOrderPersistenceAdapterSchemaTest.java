package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.out.persistence.mongodb;

import pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.config.MaintenanceOrderSchemaPersistenceAdapter;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class MaintenanceOrderPersistenceAdapterSchemaTest {

    @Test
    void serializedMaintenanceOrderCostSchemaKeepsMaximumAsTheSameDouble() throws Exception {
        Method decimalCostProp = MaintenanceOrderSchemaPersistenceAdapter.class.getDeclaredMethod("decimalCostProp");
        decimalCostProp.setAccessible(true);

        Document schema = (Document) decimalCostProp.invoke(null);
        Object maximum = schema.get("maximum");
        assertInstanceOf(Double.class, maximum);
        assertEquals(Double.doubleToLongBits(99_999_999.99d),
                Double.doubleToLongBits((Double) maximum));

        Document serializedSchema = Document.parse(schema.toJson());
        Object serializedMaximum = serializedSchema.get("maximum");
        assertInstanceOf(Double.class, serializedMaximum);
        assertEquals(Double.doubleToLongBits(99_999_999.99d),
                Double.doubleToLongBits((Double) serializedMaximum));
    }
}
