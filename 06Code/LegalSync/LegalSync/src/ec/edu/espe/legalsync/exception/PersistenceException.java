package ec.edu.espe.legalsync.exception;

/**
 * Exception thrown when reading or writing local JSON persistence files or CSV
 * reports fails (NFR-002, NFR-003, NFR-005).
 *
 * @author CodeLex Team, ESPE
 */
public class PersistenceException extends LegalSyncException {

    private static final long serialVersionUID = 1L;

    public PersistenceException(String message) {
        super("ERR-PERSISTENCE", message);
    }

    public PersistenceException(String errorCode, String message) {
        super(errorCode, message);
    }

    public PersistenceException(String message, Throwable cause) {
        super("ERR-PERSISTENCE", message, cause);
    }

    public PersistenceException(String errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
}
