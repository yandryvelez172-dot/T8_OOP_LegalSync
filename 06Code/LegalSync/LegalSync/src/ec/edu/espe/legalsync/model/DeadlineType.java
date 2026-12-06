package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;

/**
 * Types of procedural deadlines, hearings, and tasks (FR-007.1).
 *
 * @author CodeLex Team, ESPE
 */
public enum DeadlineType {

    HEARING("Audiencia"),
    FILING("Escrito / Presentación"),
    TASK("Tarea procesal");

    private final String displayName;

    DeadlineType(String displayName) {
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
        for (DeadlineType type : values()) {
            if (type.name().equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    public static DeadlineType fromString(String value) throws ValidationException {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException("ERR-INVALID-DEADLINE-TYPE",
                    "El tipo de diligencia es obligatorio. Valores permitidos: HEARING, FILING, TASK.");
        }
        String normalized = value.trim().toUpperCase();
        for (DeadlineType type : values()) {
            if (type.name().equals(normalized)) {
                return type;
            }
        }
        throw new ValidationException("ERR-INVALID-DEADLINE-TYPE",
                "Tipo de diligencia no válido: '" + value + "'. Valores permitidos: HEARING, FILING, TASK.");
    }
}
