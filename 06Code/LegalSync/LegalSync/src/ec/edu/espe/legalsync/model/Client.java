package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;

/**
 * Domain entity representing a client of the law firm (FR-003.1).
 * Associated with CaseFile via Aggregation.
 *
 * @author CodeLex Team, ESPE
 */
public class Client {

    private int clientId;
    private String idNumber;
    private String name;
    private String phone;
    private String email;
    private String address;

    public Client() {
    }

    public Client(int clientId, String idNumber, String name, String phone, String email, String address) {
        this.clientId = clientId;
        this.idNumber = (idNumber != null) ? idNumber.trim() : "";
        this.name = (name != null) ? name.trim() : "";
        this.phone = (phone != null) ? phone.trim() : "";
        this.email = (email != null) ? email.trim() : "";
        this.address = (address != null) ? address.trim() : "";
    }

    public void validate() throws ValidationException {
        if (clientId <= 0) {
            throw new ValidationException("ERR-CLIENT-ID", "El identificador del cliente debe ser mayor que cero.");
        }
        if (idNumber == null || idNumber.trim().isEmpty()) {
            throw new ValidationException("ERR-CLIENT-IDNUM", "La cédula o RUC del cliente es obligatoria.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException("ERR-CLIENT-NAME", "El nombre completo del cliente es obligatorio.");
        }
        if (phone == null || phone.trim().isEmpty()) {
            throw new ValidationException("ERR-CLIENT-PHONE", "El teléfono del cliente es obligatorio.");
        }
        if (email == null || email.trim().isEmpty() || !email.contains("@")) {
            throw new ValidationException("ERR-CLIENT-EMAIL", "El correo electrónico del cliente no es válido.");
        }
        if (address == null || address.trim().isEmpty()) {
            throw new ValidationException("ERR-CLIENT-ADDRESS", "La dirección del cliente es obligatoria.");
        }
    }

    public boolean register() {
        return this.clientId > 0
                && this.idNumber != null && !this.idNumber.trim().isEmpty()
                && this.name != null && !this.name.trim().isEmpty()
                && this.phone != null && !this.phone.trim().isEmpty()
                && this.email != null && !this.email.trim().isEmpty()
                && this.address != null && !this.address.trim().isEmpty();
    }

    public boolean update(String phone, String email, String address) {
        if (phone != null && !phone.trim().isEmpty()) {
            this.phone = phone.trim();
        }
        if (email != null && !email.trim().isEmpty()) {
            this.email = email.trim();
        }
        if (address != null && !address.trim().isEmpty()) {
            this.address = address.trim();
        }
        return true;
    }

    public void updateProfile(String name, String phone, String email, String address) throws ValidationException {
        if (name != null && !name.trim().isEmpty()) {
            this.name = name.trim();
        }
        if (phone != null && !phone.trim().isEmpty()) {
            this.phone = phone.trim();
        }
        if (email != null && !email.trim().isEmpty()) {
            if (!email.contains("@")) {
                throw new ValidationException("ERR-CLIENT-EMAIL", "El correo electrónico del cliente no es válido.");
            }
            this.email = email.trim();
        }
        if (address != null && !address.trim().isEmpty()) {
            this.address = address.trim();
        }
    }

    public String getDetails() {
        return String.format("ID Cliente: %d | Cédula/RUC: %-13s | Nombre: %-22s | Teléfono: %-12s | Correo: %-22s | Dirección: %s",
                clientId, idNumber, name, phone, email, address);
    }

    public int getClientId() {
        return clientId;
    }

    public void setClientId(int clientId) {
        this.clientId = clientId;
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

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        if (phone != null) {
            this.phone = phone.trim();
        }
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        if (email != null) {
            this.email = email.trim();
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
