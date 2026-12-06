package ec.edu.espe.legalsync.exception;

/**
 * Exception thrown when a requested domain entity (user, client, case, expense,
 * deadline, document, or evidence) cannot be found.
 *
 * @author CodeLex Team, ESPE
 */
public class EntityNotFoundException extends LegalSyncException {

    private static final long serialVersionUID = 1L;

    public EntityNotFoundException(String message) {
        super("ERR-NOT-FOUND", message);
    }

    public EntityNotFoundException(String errorCode, String message) {
        super(errorCode, message);
    }

    public EntityNotFoundException(String message, Throwable cause) {
        super("ERR-NOT-FOUND", message, cause);
    }
}
