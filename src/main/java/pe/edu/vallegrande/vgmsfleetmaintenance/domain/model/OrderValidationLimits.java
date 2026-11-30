package pe.edu.vallegrande.vgmsfleetmaintenance.domain.model;

/**
 * Shared business validation limits and lifecycle record status constants.
 */
public final class OrderValidationLimits {

    public static final String ACTIVE_RECORD_STATUS = "A";
    public static final String INACTIVE_RECORD_STATUS = "I";

    public static final int MAX_PATH_ID_LENGTH = 50;
    public static final int MAX_ID_LENGTH = 100;
    public static final int MAX_PLATE_LENGTH = 20;
    public static final int MAX_WORKSHOP_NAME_LENGTH = 150;
    public static final int MAX_PERSON_NAME_LENGTH = 100;
    public static final int MAX_ADDRESS_LENGTH = 250;
    public static final int MAX_SHORT_TEXT_LENGTH = 500;
    public static final int MAX_DESCRIPTION_LENGTH = 1000;
    public static final int MAX_CANCELLED_REMARKS_LENGTH = MAX_DESCRIPTION_LENGTH
            + " | Cancelled: ".length()
            + MAX_SHORT_TEXT_LENGTH;

    public static final int MAX_DECIMAL_INTEGER_DIGITS = 8;
    public static final int MONETARY_SCALE = 2;
    public static final String MIN_COST_TEXT = "0.00";
    public static final String MAX_COST_TEXT = "99999999.99";

    private OrderValidationLimits() {
    }
}
