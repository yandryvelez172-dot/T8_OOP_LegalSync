package ec.edu.espe.legalsync.model;

import java.util.List;

/**
 * Concrete user entity representing a Legal Assistant assigned to a specific
 * Judicial Unit (SRS Sec. 2.4 & Sec. 6).
 *
 * @author CodeLex Team, ESPE
 */
public class LegalAssistant extends User {

    private static final List<Integer> ASSISTANT_MENU_OPTIONS = List.of(2, 3, 4, 5, 6, 7, 8, 9, 0);

    private String judicialUnit;

    public LegalAssistant() {
        super(0, "", "", "", Role.LEGAL_ASSISTANT, true);
        this.judicialUnit = "";
    }

    public LegalAssistant(int userId, String name, String email, String password,
            boolean active, String judicialUnit) {
        super(userId, name, email, password, Role.LEGAL_ASSISTANT, active);
        this.judicialUnit = (judicialUnit != null) ? judicialUnit.trim() : "";
    }

    public boolean updateCaseData(CaseFile caseFile) {
        return isActive() && caseFile != null && caseFile.validateMandatoryFields();
    }

    @Override
    public boolean hasPermission(String permission) {
        if (!isActive() || permission == null) {
            return false;
        }
        String normalized = permission.trim().toUpperCase();
        return switch (normalized) {
            case PERMISSION_WRITE, PERMISSION_READ, PERMISSION_EXPORT_REPORTS -> true;
            case PERMISSION_MANAGE_USERS, PERMISSION_VIEW_AUDIT, PERMISSION_ISSUE_DISPOSITIONS -> false;
            default -> false;
        };
    }

    @Override
    public List<Integer> getAllowedMenuOptions() {
        return ASSISTANT_MENU_OPTIONS;
    }

    @Override
    public String getRoleCapabilitiesSummary() {
        return "Asistencia procesal por unidad judicial: actualización de tareas, documentos, evidencias y consulta de casos.";
    }

    @Override
    public String getDetails() {
        String statusText = isActive() ? "Activo" : "Inactivo";
        return String.format("ID: %d | Nombre: %-22s | Correo: %-26s | Rol: %-18s | Unidad Judicial: %-22s | Estado: %s",
                getUserId(), getName(), getEmail(), Role.LEGAL_ASSISTANT.getDisplayName(), judicialUnit, statusText);
    }

    public String getJudicialUnit() {
        return judicialUnit;
    }

    public void setJudicialUnit(String judicialUnit) {
        if (judicialUnit != null) {
            this.judicialUnit = judicialUnit.trim();
        }
    }
}
