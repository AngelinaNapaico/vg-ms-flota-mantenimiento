package pe.edu.vallegrande.vgmsfleetmaintenance.domain.model;

/** Shared fallback values used when identity or upstream context is unavailable. */
public final class MaintenanceOrderFallbackConstants {

    public static final String ANONYMOUS_ACTOR = "ANONYMOUS";
    public static final String UNKNOWN_VALUE = "UNKNOWN";
    public static final String NOT_AVAILABLE_VALUE = "N/A";

    private MaintenanceOrderFallbackConstants() {
    }
}
