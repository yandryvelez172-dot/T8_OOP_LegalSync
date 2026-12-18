package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;
import java.time.LocalDate;

/**
 * Composed entity storing metadata and local file path reference of a piece of
 * legal evidence linked to a CaseFile (SRS FR-008.1, FR-008.2, Sec. 6).
 *
 * @author CodeLex Team, ESPE
 */
public class Evidence {

    private int evidenceId;
    private int caseId;
    private String description;
    private String type;
    private String filePath;
    private LocalDate collectionDate;

    public Evidence() {
    }

    public Evidence(int evidenceId, String description, String type, String filePath, LocalDate collectionDate) {
        this.evidenceId = evidenceId;
        this.description = (description != null) ? description.trim() : "";
        this.type = (type != null) ? type.trim().toUpperCase() : "";
        this.filePath = (filePath != null) ? filePath.trim() : "";
        this.collectionDate = collectionDate;
    }

    public Evidence(int evidenceId, int caseId, String description, String type, String filePath, LocalDate collectionDate) {
        this(evidenceId, description, type, filePath, collectionDate);
        this.caseId = caseId;
    }

    public void validate() throws ValidationException {
        if (evidenceId <= 0) {
            throw new ValidationException("ERR-EVIDENCE-ID", "El identificador de la evidencia debe ser mayor que cero.");
        }
        if (description == null || description.trim().isEmpty()) {
            throw new ValidationException("ERR-EVIDENCE-DESC", "La descripción de la evidencia es obligatoria.");
        }
        if (type == null || type.trim().isEmpty()) {
            throw new ValidationException("ERR-EVIDENCE-TYPE", "El tipo de evidencia es obligatorio.");
        }
        if (filePath == null || filePath.trim().isEmpty()) {
            throw new ValidationException("ERR-EVIDENCE-PATH", "La ruta local del archivo de evidencia es obligatoria.");
        }
        if (collectionDate == null) {
            throw new ValidationException("ERR-EVIDENCE-DATE", "La fecha de recolección de la evidencia es obligatoria (AAAA-MM-DD).");
        }
    }

    public boolean register() {
        return this.evidenceId > 0
                && this.description != null && !this.description.trim().isEmpty()
                && this.filePath != null && !this.filePath.trim().isEmpty()
                && this.collectionDate != null;
    }

    public String getDetails() {
        String dateText = (collectionDate != null) ? collectionDate.toString() : "N/A";
        return String.format("ID Evidencia: %d | Tipo: %-12s | Fecha: %-10s | Descripción: %-24s | Ruta: %s",
                evidenceId, type, dateText, description, filePath);
    }

    public int getEvidenceId() {
        return evidenceId;
    }

    public void setEvidenceId(int evidenceId) {
        this.evidenceId = evidenceId;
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

    public String getType() {
        return type;
    }

    public void setType(String type) {
        if (type != null) {
            this.type = type.trim().toUpperCase();
        }
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        if (filePath != null) {
            this.filePath = filePath.trim();
        }
    }

    public LocalDate getCollectionDate() {
        return collectionDate;
    }

    public void setCollectionDate(LocalDate collectionDate) {
        this.collectionDate = collectionDate;
    }

    @Override
    public String toString() {
        return getDetails();
    }
}
