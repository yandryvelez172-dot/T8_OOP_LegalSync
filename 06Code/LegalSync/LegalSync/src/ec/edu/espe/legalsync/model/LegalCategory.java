package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;

/**
 * Legal practice areas supported for case classification (FR-004.1, FR-005.1).
 *
 * @author CodeLex Team, ESPE
 */
public enum LegalCategory {

    CRIMINAL("Penal"),
    FAMILY("Familia / Alimentos"),
    CIVIL("Civil"),
    LABOR("Laboral"),
    TRANSIT("Tránsito");

    private final String displayName;

    LegalCategory(String displayName) {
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
        for (LegalCategory category : values()) {
            if (category.name().equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    public static LegalCategory fromString(String value) throws ValidationException {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException("ERR-INVALID-CATEGORY",
                    "La categoría legal es obligatoria. Valores permitidos: CRIMINAL, FAMILY, CIVIL, LABOR, TRANSIT.");
        }
        String normalized = value.trim().toUpperCase();
        for (LegalCategory category : values()) {
            if (category.name().equals(normalized)) {
                return category;
            }
        }
        throw new ValidationException("ERR-INVALID-CATEGORY",
                "Categoría legal no válida: '" + value + "'. Valores permitidos: CRIMINAL, FAMILY, CIVIL, LABOR, TRANSIT.");
    }
}
