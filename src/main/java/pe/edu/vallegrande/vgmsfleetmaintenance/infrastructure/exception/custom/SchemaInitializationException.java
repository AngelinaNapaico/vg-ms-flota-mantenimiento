package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.exception.custom;

/**
 * Sanitized error raised when MongoDB schema initialization fails.
 */
public class SchemaInitializationException extends RuntimeException {

    public static final String SAFE_MESSAGE = "MongoDB schema initialization failed; application startup continues";

    public SchemaInitializationException() {
        super(SAFE_MESSAGE);
    }
}
