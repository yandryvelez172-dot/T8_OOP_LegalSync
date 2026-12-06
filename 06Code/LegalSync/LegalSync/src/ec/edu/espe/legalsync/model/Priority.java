package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;

/**
 * Priority levels for judicial case files (FR-004.1).
 *
 * @author CodeLex Team, ESPE
 */
public enum Priority {

    HIGH("Alta"),
    MEDIUM("Media"),
    LOW("Baja");

    private final String displayName;

    Priority(String displayName) {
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
        for (Priority priority : values()) {
            if (priority.name().equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    public static Priority fromString(String value) throws ValidationException {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException("ERR-INVALID-PRIORITY",
                    "La prioridad del caso es obligatoria. Valores permitidos: HIGH, MEDIUM, LOW.");
        }
        String normalized = value.trim().toUpperCase();
        for (Priority priority : values()) {
            if (priority.name().equals(normalized)) {
                return priority;
            }
        }
        throw new ValidationException("ERR-INVALID-PRIORITY",
                "Prioridad no válida: '" + value + "'. Valores permitidos: HIGH, MEDIUM, LOW.");
    }
}
