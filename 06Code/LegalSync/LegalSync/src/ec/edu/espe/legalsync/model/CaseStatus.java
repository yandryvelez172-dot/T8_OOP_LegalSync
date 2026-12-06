package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;

/**
 * Procedural statuses for a legal case file (FR-004.1, FR-004.2).
 *
 * @author CodeLex Team, ESPE
 */
public enum CaseStatus {

    ACTIVE("Activo"),
    PASSIVE("Pasivo"),
    IN_PROGRESS("En progreso"),
    SUSPENDED("Suspendido"),
    CLOSED("Cerrado");

    private final String displayName;

    CaseStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static boolean isValid(String value) {
        if (value == null || value.trim().isEmpty()) {
            return false;
        }
        String normalized = value.trim().toUpperCase();
        for (CaseStatus status : values()) {
            if (status.name().equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    public static CaseStatus fromString(String value) throws ValidationException {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException("ERR-INVALID-STATUS",
                    "El estado del caso es obligatorio. Valores permitidos: ACTIVE, PASSIVE, IN_PROGRESS, SUSPENDED, CLOSED.");
        }
        String normalized = value.trim().toUpperCase();
        for (CaseStatus status : values()) {
            if (status.name().equals(normalized)) {
                return status;
            }
        }
        throw new ValidationException("ERR-INVALID-STATUS",
                "Estado del caso no válido: '" + value + "'. Valores permitidos: ACTIVE, PASSIVE, IN_PROGRESS, SUSPENDED, CLOSED.");
    }
}
