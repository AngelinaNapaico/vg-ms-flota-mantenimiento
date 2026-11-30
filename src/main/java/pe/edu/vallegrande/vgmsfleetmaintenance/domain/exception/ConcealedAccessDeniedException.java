package pe.edu.vallegrande.vgmsfleetmaintenance.domain.exception;

/**
 * Marks an ownership denial whose public response must conceal resource existence.
 */
public final class ConcealedAccessDeniedException extends DomainException {

    public ConcealedAccessDeniedException(String notFoundMessage) {
        super(notFoundMessage, true);
    }
}
