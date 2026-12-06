package ec.edu.espe.legalsync.exception;

/**
 * Exception thrown when an authenticated user attempts an operation outside
 * their role privileges (SRS R-002, BR-001, BR-002).
 *
 * @author CodeLex Team, ESPE
 */
public class UnauthorizedActionException extends LegalSyncException {

    private static final long serialVersionUID = 1L;

    public UnauthorizedActionException(String message) {
        super("ERR-UNAUTHORIZED", message);
    }

    public UnauthorizedActionException(String errorCode, String message) {
        super(errorCode, message);
    }

    public UnauthorizedActionException(String message, Throwable cause) {
        super("ERR-UNAUTHORIZED", message, cause);
    }
}
