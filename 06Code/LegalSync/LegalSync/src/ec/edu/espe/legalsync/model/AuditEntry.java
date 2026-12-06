package ec.edu.espe.legalsync.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Audit trail entry tracking state-changing operations performed by staff
 * members (SRS FR-009.1, BR-006, Sec. 6).
 *
 * @author CodeLex Team, ESPE
 */
public class AuditEntry {

    public static final DateTimeFormatter DISPLAY_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private LocalDateTime dateTime;
    private String userEmail;
    private Role role;
    private String action;
    private String docketNumber;

    public AuditEntry() {
    }

    public AuditEntry(LocalDateTime dateTime, String userEmail, Role role, String action, String docketNumber) {
        this.dateTime = (dateTime != null) ? dateTime : LocalDateTime.now();
        this.userEmail = (userEmail != null) ? userEmail.trim() : "SYSTEM";
        this.role = role;
        this.action = (action != null) ? action.trim() : "";
        this.docketNumber = (docketNumber != null) ? docketNumber.trim() : "N/A";
    }

    public String toLogLine() {
        String formattedTime = (dateTime != null) ? dateTime.format(DISPLAY_FORMATTER) : "N/A";
        String roleText = (role != null) ? role.getDisplayName() : "Sistema";
        return String.format("[%s] Usuario: %-24s | Rol: %-18s | Juicio: %-16s | Acción: %s",
                formattedTime, userEmail, roleText, docketNumber, action);
    }

    public LocalDateTime getDateTime() {
        return dateTime;
    }

    public void setDateTime(LocalDateTime dateTime) {
        this.dateTime = dateTime;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        if (userEmail != null) {
            this.userEmail = userEmail.trim();
        }
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        if (action != null) {
            this.action = action.trim();
        }
    }

    public String getDocketNumber() {
        return docketNumber;
    }

    public void setDocketNumber(String docketNumber) {
        if (docketNumber != null) {
            this.docketNumber = docketNumber.trim();
        }
    }

    @Override
    public String toString() {
        return toLogLine();
    }
}
