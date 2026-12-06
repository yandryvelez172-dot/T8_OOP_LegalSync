package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.utils.PasswordEncryptor;
import java.util.List;

/**
 * Abstract base entity representing an authenticated staff member of the law firm.
 * Enforces strict encapsulation and polymorphic Role-Based Access Control (FR-001, FR-002).
 *
 * @author CodeLex Team, ESPE
 */
public abstract class User implements Permissible {

    private int userId;
    private String name;
    private String email;
    private String password;
    private Role role;
    private boolean active;
    private transient boolean authenticated;

    protected User() {
        this.active = true;
        this.authenticated = false;
    }

    protected User(int userId, String name, String email, String password, Role role, boolean active) {
        this.userId = userId;
        this.name = (name != null) ? name.trim() : "";
        this.email = (email != null) ? email.trim() : "";
        this.password = (password != null) ? password : "";
        this.role = role;
        this.active = active;
        this.authenticated = false;
    }

    public static boolean isValidRole(String roleToCheck) {
        return Role.isValid(roleToCheck);
    }

    public boolean login(String inputEmail, String inputPassword) {
        if (!this.active || inputEmail == null || inputPassword == null || this.email == null || this.password == null) {
            return false;
        }
        boolean matches = this.email.equalsIgnoreCase(inputEmail.trim())
                && PasswordEncryptor.matches(inputPassword, this.password);
        if (matches) {
            this.authenticated = true;
        }
        return matches;
    }

    public void logout() {
        this.authenticated = false;
    }

    public boolean changePassword(String oldPass, String newPass) {
        if (this.password != null
                && PasswordEncryptor.matches(oldPass, this.password)
                && newPass != null
                && !newPass.trim().isEmpty()) {
            this.password = PasswordEncryptor.encrypt(newPass.trim());
            return true;
        }
        return false;
    }

    public void validate() throws ValidationException {
        if (userId <= 0) {
            throw new ValidationException("ERR-USER-ID", "El identificador del usuario debe ser mayor que cero.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException("ERR-USER-NAME", "El nombre completo del usuario es obligatorio.");
        }
        if (email == null || email.trim().isEmpty() || !email.contains("@")) {
            throw new ValidationException("ERR-USER-EMAIL", "Debe ingresar un correo electrónico válido.");
        }
        if (password == null || password.trim().isEmpty()) {
            throw new ValidationException("ERR-USER-PASSWORD", "La contraseña del usuario es obligatoria.");
        }
        if (role == null) {
            throw new ValidationException("ERR-USER-ROLE", "El usuario debe tener un rol asignado.");
        }
    }

    @Override
    public abstract boolean hasPermission(String permission);

    @Override
    public abstract List<Integer> getAllowedMenuOptions();

    @Override
    public abstract String getRoleCapabilitiesSummary();

    public abstract String getDetails();

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name != null) {
            this.name = name.trim();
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

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        if (password != null) {
            this.password = password;
        }
    }

    @Override
    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        if (role != null) {
            this.role = role;
        }
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    @Override
    public String toString() {
        return getDetails();
    }
}
