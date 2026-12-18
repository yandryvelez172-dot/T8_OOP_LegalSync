package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;
import java.time.LocalDate;

/**
 * Composed entity storing metadata and local file path reference of a legal
 * document linked to a CaseFile (FR-008.1, FR-008.2).
 *
 * @author CodeLex Team, ESPE
 */
public class Document {

    private int documentId;
    private int caseId;
    private String name;
    private String type;
    private String filePath;
    private LocalDate uploadDate;

    public Document() {
    }

    public Document(int documentId, String name, String type, String filePath, LocalDate uploadDate) {
        this.documentId = documentId;
        this.name = (name != null) ? name.trim() : "";
        this.type = (type != null) ? type.trim().toUpperCase() : "";
        this.filePath = (filePath != null) ? filePath.trim() : "";
        this.uploadDate = uploadDate;
    }

    public Document(int documentId, int caseId, String name, String type, String filePath, LocalDate uploadDate) {
        this(documentId, name, type, filePath, uploadDate);
        this.caseId = caseId;
    }

    public void validate() throws ValidationException {
        if (documentId <= 0) {
            throw new ValidationException("ERR-DOCUMENT-ID", "El identificador del documento debe ser mayor que cero.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException("ERR-DOCUMENT-NAME", "El nombre del documento es obligatorio.");
        }
        if (type == null || type.trim().isEmpty()) {
            throw new ValidationException("ERR-DOCUMENT-TYPE", "El tipo o formato del documento es obligatorio.");
        }
        if (filePath == null || filePath.trim().isEmpty()) {
            throw new ValidationException("ERR-DOCUMENT-PATH", "La ruta local del archivo del documento es obligatoria.");
        }
        if (uploadDate == null) {
            throw new ValidationException("ERR-DOCUMENT-DATE", "La fecha de carga del documento es obligatoria (AAAA-MM-DD).");
        }
    }

    public boolean register() {
        return this.documentId > 0
                && this.name != null && !this.name.trim().isEmpty()
                && this.filePath != null && !this.filePath.trim().isEmpty()
                && this.uploadDate != null;
    }

    public String getDetails() {
        String dateText = (uploadDate != null) ? uploadDate.toString() : "N/A";
        return String.format("ID Doc: %d | Tipo: %-10s | Nombre: %-22s | Fecha: %-10s | Ruta: %s",
                documentId, type, name, dateText, filePath);
    }

    public int getDocumentId() {
        return documentId;
    }

    public void setDocumentId(int documentId) {
        this.documentId = documentId;
    }

    public int getCaseId() {
        return caseId;
    }

    public void setCaseId(int caseId) {
        this.caseId = caseId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name != null) {
            this.name = name.trim();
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

    public LocalDate getUploadDate() {
        return uploadDate;
    }

    public void setUploadDate(LocalDate uploadDate) {
        this.uploadDate = uploadDate;
    }

    @Override
    public String toString() {
        return getDetails();
    }
}
