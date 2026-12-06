package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Composed entity representing a procedural disposition, court hearing, or
 * pending task within a CaseFile (SRS FR-007, BR-005, Sec. 6).
 *
 * @author CodeLex Team, ESPE
 */
public class Deadline implements Comparable<Deadline> {

    private int deadlineId;
    private int caseId;
    private String description;
    private String disposition;
    private DeadlineType type;
    private LocalDate targetDate;
    private String assignedUser;
    private boolean completed;

    public Deadline() {
        this.completed = false;
        this.type = DeadlineType.TASK;
    }

    public Deadline(int deadlineId, int caseId, String description, String disposition,
            DeadlineType type, LocalDate targetDate, String assignedUser, boolean completed) {
        this.deadlineId = deadlineId;
        this.caseId = caseId;
        this.description = (description != null) ? description.trim() : "";
        this.disposition = (disposition != null) ? disposition.trim() : "";
        this.type = type;
        this.targetDate = targetDate;
        this.assignedUser = (assignedUser != null) ? assignedUser.trim() : "";
        this.completed = completed;
    }

    public void validate() throws ValidationException {
        if (deadlineId <= 0) {
            throw new ValidationException("ERR-DEADLINE-ID", "El identificador de la tarea o diligencia debe ser mayor que cero.");
        }
        if (caseId <= 0) {
            throw new ValidationException("ERR-DEADLINE-CASE", "La diligencia debe pertenecer a un ID de caso válido.");
        }
        if (description == null || description.trim().isEmpty()) {
            throw new ValidationException("ERR-DEADLINE-DESC", "La descripción de la diligencia o audiencia es obligatoria.");
        }
        if (type == null) {
            throw new ValidationException("ERR-DEADLINE-TYPE", "El tipo de diligencia es obligatorio (HEARING, FILING, TASK).");
        }
        if (targetDate == null) {
            throw new ValidationException("ERR-DEADLINE-DATE", "La fecha objetivo es obligatoria (AAAA-MM-DD).");
        }
    }

    /**
     * Calculates remaining calendar days according to BR-005: Target Date - Current Date.
     *
     * @return remaining days (negative if overdue, zero if targetDate is null or today)
     */
    public int calculateRemainingDays() {
        if (this.targetDate == null) {
            return 0;
        }
        return (int) ChronoUnit.DAYS.between(LocalDate.now(), this.targetDate);
    }

    public void markCompleted() {
        this.completed = true;
    }

    public String getDetails() {
        int remaining = calculateRemainingDays();
        String dateText = (targetDate != null) ? targetDate.toString() : "N/A";
        String typeText = (type != null) ? type.getDisplayName() : "N/A";
        String stateText;
        if (completed) {
            stateText = "COMPLETADA";
        } else if (remaining < 0) {
            stateText = "VENCIDA (" + Math.abs(remaining) + " días)";
        } else {
            stateText = "PENDIENTE (" + remaining + " días)";
        }
        return String.format("ID Tarea: %d | Caso: %d | Fecha: %-10s | Tipo: %-20s | Asignado: %-22s | Estado: %-20s | Disposición: %s (%s)",
                deadlineId, caseId, dateText, typeText, assignedUser, stateText, disposition, description);
    }

    @Override
    public int compareTo(Deadline other) {
        if (other == null) {
            return -1;
        }
        if (this.targetDate == null && other.targetDate == null) {
            return Integer.compare(this.deadlineId, other.deadlineId);
        }
        if (this.targetDate == null) {
            return 1;
        }
        if (other.targetDate == null) {
            return -1;
        }
        int cmp = this.targetDate.compareTo(other.targetDate);
        return (cmp != 0) ? cmp : Integer.compare(this.deadlineId, other.deadlineId);
    }

    public int getDeadlineId() {
        return deadlineId;
    }

    public void setDeadlineId(int deadlineId) {
        this.deadlineId = deadlineId;
    }

    public int getCaseId() {
        return caseId;
    }

    public void setCaseId(int caseId) {
        this.caseId = caseId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        if (description != null) {
            this.description = description.trim();
        }
    }

    public String getDisposition() {
        return disposition;
    }

    public void setDisposition(String disposition) {
        if (disposition != null) {
            this.disposition = disposition.trim();
        }
    }

    public DeadlineType getType() {
        return type;
    }

    public void setType(DeadlineType type) {
        if (type != null) {
            this.type = type;
        }
    }

    public LocalDate getTargetDate() {
        return targetDate;
    }

    public void setTargetDate(LocalDate targetDate) {
        this.targetDate = targetDate;
    }

    public String getAssignedUser() {
        return assignedUser;
    }

    public void setAssignedUser(String assignedUser) {
        if (assignedUser != null) {
            this.assignedUser = assignedUser.trim();
        }
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    @Override
    public String toString() {
        return getDetails();
    }
}
