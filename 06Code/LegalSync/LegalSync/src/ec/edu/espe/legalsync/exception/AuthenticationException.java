package ec.edu.espe.legalsync.exception;

/**
 * Exception thrown when user login or credential verification fails (FR-002).
 *
 * @author CodeLex Team, ESPE
 */
public class AuthenticationException extends LegalSyncException {

    private static final long serialVersionUID = 1L;

    public AuthenticationException(String message) {
        super("ERR-AUTH", message);
    }

    public AuthenticationException(String errorCode, String message) {
        super(errorCode, message);
    }

    public AuthenticationException(String message, Throwable cause) {
        super("ERR-AUTH", message, cause);
    }
}
