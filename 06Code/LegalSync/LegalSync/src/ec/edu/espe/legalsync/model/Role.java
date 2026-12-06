package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;

/**
 * Six-tier staff role hierarchy defined in LegalSync SRS v2.0 (FR-001.1).
 *
 * @author CodeLex Team, ESPE
 */
public enum Role {

    DIRECTOR("Director Principal"),
    PARTNER("Socio"),
    ASSOCIATE_LAWYER("Abogado Asociado"),
    JUNIOR_LAWYER("Abogado Junior"),
    LEGAL_ASSISTANT("Asistente Legal"),
    SECRETARY("Secretaria");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isLawyerRole() {
        return this == DIRECTOR
                || this == PARTNER
                || this == ASSOCIATE_LAWYER
                || this == JUNIOR_LAWYER;
    }

    public boolean canViewAuditLog() {
        return this == DIRECTOR || this == PARTNER;
    }

    public boolean isReadOnly() {
        return this == SECRETARY;
    }

    public static boolean isValid(String value) {
        if (value == null || value.trim().isEmpty()) {
            return false;
        }
        String normalized = value.trim().toUpperCase();
        for (Role role : values()) {
            if (role.name().equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    public static Role fromString(String value) throws ValidationException {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException("ERR-INVALID-ROLE",
                    "El rol es obligatorio. Valores permitidos: DIRECTOR, PARTNER, ASSOCIATE_LAWYER, JUNIOR_LAWYER, LEGAL_ASSISTANT, SECRETARY.");
        }
        String normalized = value.trim().toUpperCase();
        for (Role role : values()) {
            if (role.name().equals(normalized)) {
                return role;
            }
        }
        throw new ValidationException("ERR-INVALID-ROLE",
                "Rol no válido: '" + value + "'. Valores permitidos: DIRECTOR, PARTNER, ASSOCIATE_LAWYER, JUNIOR_LAWYER, LEGAL_ASSISTANT, SECRETARY.");
    }
}
