package pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception;

/**
 * Domain exception for business rule violations, invariants, and missing domain entities.
 * Free of Spring or HTTP framework dependencies.
 */
public class DomainException extends RuntimeException {

    public static final String ACTIVE_ORDER_CONFLICT_MESSAGE =
            "Operational resource already has an active maintenance order";

    private final boolean notFound;
    private final boolean conflict;

    public DomainException(String message) {
        this(message, false, false);
    }

    public DomainException(String message, Throwable cause) {
        super(message, cause);
        this.notFound = false;
        this.conflict = false;
    }

    protected DomainException(String message, boolean notFound) {
        this(message, notFound, false);
    }

    private DomainException(String message, boolean notFound, boolean conflict) {
        super(message);
        this.notFound = notFound;
        this.conflict = conflict;
    }

    public static DomainException notFound(String message) {
        return new DomainException(message, true, false);
    }

    public static DomainException conflict(String message) {
        return new DomainException(message, false, true);
    }

    public boolean isNotFound() {
        return notFound;
    }

    public boolean isConflict() {
        return conflict;
    }
}
