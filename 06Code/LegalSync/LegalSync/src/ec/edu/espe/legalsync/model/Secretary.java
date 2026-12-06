package ec.edu.espe.legalsync.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Concrete user entity representing the Secretary profile, strictly restricted
 * to read-only visualization of case statuses, schedule calendar, client debts,
 * and CSV billing reports (SRS FR-001.3, BR-002, Sec. 6).
 *
 * @author CodeLex Team, ESPE
 */
public class Secretary extends User {

    private static final List<Integer> SECRETARY_MENU_OPTIONS = List.of(2, 5, 6, 7, 8, 9, 0);

    private String officeArea;

    public Secretary() {
        super(0, "", "", "", Role.SECRETARY, true);
        this.officeArea = "";
    }

    public Secretary(int userId, String name, String email, String password,
            boolean active, String officeArea) {
        super(userId, name, email, password, Role.SECRETARY, active);
        this.officeArea = (officeArea != null) ? officeArea.trim() : "";
    }

    public String viewCaseStatus(CaseFile caseFile) {
        if (caseFile == null) {
            return "Expediente no disponible.";
        }
        String statusLabel = (caseFile.getStatus() != null)
                ? caseFile.getStatus().getDisplayName()
                : "Sin estado";
        return String.format("Caso #%d | Juicio: %s | Estado: %s",
                caseFile.getCaseId(), caseFile.getDocketNumber(), statusLabel);
    }

    public List<Deadline> getChronologicalSchedule(List<Deadline> deadlines) {
        if (deadlines == null || deadlines.isEmpty()) {
            return Collections.emptyList();
        }
        List<Deadline> ordered = new ArrayList<>(deadlines);
        Collections.sort(ordered);
        return Collections.unmodifiableList(ordered);
    }

    public void viewScheduleCalendar(List<Deadline> deadlines) {
        List<Deadline> ordered = getChronologicalSchedule(deadlines);
        if (ordered.isEmpty()) {
            System.out.println("  No existen audiencias ni tareas programadas.");
            return;
        }
        for (Deadline deadline : ordered) {
            System.out.println("  " + deadline.getDetails());
        }
    }

    public List<Expense> viewCaseExpenses(CaseFile caseFile) {
        if (caseFile == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(caseFile.getExpenses());
    }

    @Override
    public boolean hasPermission(String permission) {
        if (!isActive() || permission == null) {
            return false;
        }
        String normalized = permission.trim().toUpperCase();
        return switch (normalized) {
            case PERMISSION_READ, PERMISSION_EXPORT_REPORTS -> true;
            case PERMISSION_WRITE, PERMISSION_MANAGE_USERS, PERMISSION_VIEW_AUDIT, PERMISSION_ISSUE_DISPOSITIONS -> false;
            default -> false;
        };
    }

    @Override
    public List<Integer> getAllowedMenuOptions() {
        return SECRETARY_MENU_OPTIONS;
    }

    @Override
    public String getRoleCapabilitiesSummary() {
        return "Solo lectura: consulta de estados de juicios, agenda cronológica, deudas de clientes y exportación de reportes CSV.";
    }

    @Override
    public String getDetails() {
        String statusText = isActive() ? "Activo" : "Inactivo";
        return String.format("ID: %d | Nombre: %-22s | Correo: %-26s | Rol: %-18s | Área: %-22s | Estado: %s",
                getUserId(), getName(), getEmail(), Role.SECRETARY.getDisplayName(), officeArea, statusText);
    }

    public String getOfficeArea() {
        return officeArea;
    }

    public void setOfficeArea(String officeArea) {
        if (officeArea != null) {
            this.officeArea = officeArea.trim();
        }
    }
}
