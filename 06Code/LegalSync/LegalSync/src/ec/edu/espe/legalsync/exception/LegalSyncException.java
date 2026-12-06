package ec.edu.espe.legalsync.exception;

/**
 * Base checked exception for all domain and operational errors in LegalSync.
 *
 * @author CodeLex Team, ESPE
 */
public class LegalSyncException extends Exception {

    private static final long serialVersionUID = 1L;

    private String errorCode;

    public LegalSyncException(String message) {
        super(message);
        this.errorCode = "ERR-GENERAL";
    }

    public LegalSyncException(String errorCode, String message) {
        super(message);
        this.errorCode = (errorCode != null && !errorCode.trim().isEmpty()) ? errorCode : "ERR-GENERAL";
    }

    public LegalSyncException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = (errorCode != null && !errorCode.trim().isEmpty()) ? errorCode : "ERR-GENERAL";
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        if (errorCode != null && !errorCode.trim().isEmpty()) {
            this.errorCode = errorCode;
        }
    }
}
