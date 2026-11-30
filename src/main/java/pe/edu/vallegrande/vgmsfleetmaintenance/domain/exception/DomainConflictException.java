package pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception;

/** Represents a business operation that conflicts with existing domain state. */
public class DomainConflictException extends RuntimeException {

    public DomainConflictException(String message) {
        super(message);
    }
}
