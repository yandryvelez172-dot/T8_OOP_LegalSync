package ec.edu.espe.legalsync.exception;

/**
 * Exception thrown when domain fields or user inputs violate validation rules
 * (NFR-005, R-001, BR-003).
 *
 * @author CodeLex Team, ESPE
 */
public class ValidationException extends LegalSyncException {

    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super("ERR-VALIDATION", message);
    }

    public ValidationException(String errorCode, String message) {
        super(errorCode, message);
    }

    public ValidationException(String message, Throwable cause) {
        super("ERR-VALIDATION", message, cause);
    }
}
