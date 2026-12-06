package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;

/**
 * Domain entity representing the opposing party (defendant) in a legal case (FR-003.2).
 * Associated with CaseFile via Aggregation.
 *
 * @author CodeLex Team, ESPE
 */
public class Defendant {

    private int defendantId;
    private String idNumber;
    private String name;
    private String contactInfo;
    private String address;

    public Defendant() {
    }

    public Defendant(int defendantId, String idNumber, String name, String contactInfo, String address) {
        this.defendantId = defendantId;
        this.idNumber = (idNumber != null) ? idNumber.trim() : "";
        this.name = (name != null) ? name.trim() : "";
        this.contactInfo = (contactInfo != null) ? contactInfo.trim() : "";
        this.address = (address != null) ? address.trim() : "";
    }

    public void validate() throws ValidationException {
        if (defendantId <= 0) {
            throw new ValidationException("ERR-DEFENDANT-ID", "El identificador del demandado debe ser mayor que cero.");
        }
        if (idNumber == null || idNumber.trim().isEmpty()) {
            throw new ValidationException("ERR-DEFENDANT-IDNUM", "La cédula o identificación del demandado es obligatoria.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException("ERR-DEFENDANT-NAME", "El nombre completo del demandado es obligatorio.");
        }
    }

    public boolean register() {
        return this.defendantId > 0
                && this.idNumber != null && !this.idNumber.trim().isEmpty()
                && this.name != null && !this.name.trim().isEmpty();
    }

    public boolean update(String contactInfo, String address) {
        if (contactInfo != null && !contactInfo.trim().isEmpty()) {
            this.contactInfo = contactInfo.trim();
        }
        if (address != null && !address.trim().isEmpty()) {
            this.address = address.trim();
        }
        return true;
    }

    public void updateProfile(String name, String contactInfo, String address) {
        if (name != null && !name.trim().isEmpty()) {
            this.name = name.trim();
        }
        update(contactInfo, address);
    }

    public String getDetails() {
        return String.format("ID Demandado: %d | Cédula/RUC: %-13s | Nombre: %-22s | Contacto: %-18s | Dirección: %s",
                defendantId, idNumber, name, contactInfo, address);
    }

    public int getDefendantId() {
        return defendantId;
    }

    public void setDefendantId(int defendantId) {
        this.defendantId = defendantId;
    }

    public String getIdNumber() {
        return idNumber;
    }

    public void setIdNumber(String idNumber) {
        if (idNumber != null) {
            this.idNumber = idNumber.trim();
        }
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name != null) {
            this.name = name.trim();
        }
    }

    public String getContactInfo() {
        return contactInfo;
    }

    public void setContactInfo(String contactInfo) {
        if (contactInfo != null) {
            this.contactInfo = contactInfo.trim();
        }
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        if (address != null) {
            this.address = address.trim();
        }
    }

    @Override
    public String toString() {
        return getDetails();
    }
}
