package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.UnauthorizedActionException;
import ec.edu.espe.legalsync.exception.ValidationException;
import java.util.List;

/**
 * Concrete user entity representing legal practitioners across the four lawyer tiers:
 * DIRECTOR, PARTNER, ASSOCIATE_LAWYER, and JUNIOR_LAWYER (SRS Sec. 2.4 & Sec. 6).
 *
 * @author CodeLex Team, ESPE
 */
public class Lawyer extends User {

    private static final List<Integer> DIRECTOR_MENU_OPTIONS = List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 0);
    private static final List<Integer> LAWYER_MENU_OPTIONS = List.of(2, 3, 4, 5, 6, 7, 8, 9, 0);

    private String position;
    private String licenseNumber;

    public Lawyer() {
        super(0, "", "", "", Role.ASSOCIATE_LAWYER, true);
        this.position = Role.ASSOCIATE_LAWYER.getDisplayName();
        this.licenseNumber = "";
    }

    public Lawyer(int userId, String name, String email, String password, Role role,
            boolean active, String position, String licenseNumber) {
        super(userId, name, email, password, resolveLawyerRole(role), active);
        Role resolvedRole = resolveLawyerRole(role);
        this.position = (position != null && !position.trim().isEmpty())
                ? position.trim()
                : resolvedRole.getDisplayName();
        this.licenseNumber = (licenseNumber != null) ? licenseNumber.trim() : "";
    }

    public Lawyer(int userId, String name, String email, String position, String licenseNumber) {
        this(userId, name, email, "", resolveRoleFromPosition(position), true, position, licenseNumber);
    }

    private static Role resolveLawyerRole(Role role) {
        if (role != null && role.isLawyerRole()) {
            return role;
        }
        return Role.ASSOCIATE_LAWYER;
    }

    private static Role resolveRoleFromPosition(String position) {
        if (position != null && Role.isValid(position)) {
            try {
                Role parsed = Role.fromString(position);
                if (parsed.isLawyerRole()) {
                    return parsed;
                }
            } catch (ValidationException ignored) {
                // Fallback handled below
            }
        }
        return Role.ASSOCIATE_LAWYER;
    }

    public boolean isDirector() {
        return getRole() == Role.DIRECTOR;
    }

    public boolean assignUserRole(User targetUser, Role newRole)
            throws UnauthorizedActionException, ValidationException {
        if (!isDirector()) {
            throw new UnauthorizedActionException("ERR-DIRECTOR-ONLY",
                    "Acceso denegado: solo el Director Principal puede asignar o modificar roles de usuario.");
        }
        if (targetUser == null) {
            throw new ValidationException("ERR-USER-NULL",
                    "Debe especificar un usuario válido para actualizar su rol.");
        }
        if (newRole == null) {
            throw new ValidationException("ERR-INVALID-ROLE",
                    "Debe especificar un rol válido para asignar al usuario.");
        }
        targetUser.setRole(newRole);
        return true;
    }

    public void restrictUserAccess(User targetUser)
            throws UnauthorizedActionException, ValidationException {
        if (!isDirector()) {
            throw new UnauthorizedActionException("ERR-DIRECTOR-ONLY",
                    "Acceso denegado: solo el Director Principal puede deshabilitar cuentas de usuario.");
        }
        if (targetUser == null) {
            throw new ValidationException("ERR-USER-NULL",
                    "Debe especificar un usuario válido para restringir su acceso.");
        }
        targetUser.setActive(false);
    }

    public void enableUserAccess(User targetUser)
            throws UnauthorizedActionException, ValidationException {
        if (!isDirector()) {
            throw new UnauthorizedActionException("ERR-DIRECTOR-ONLY",
                    "Acceso denegado: solo el Director Principal puede habilitar cuentas de usuario.");
        }
        if (targetUser == null) {
            throw new ValidationException("ERR-USER-NULL",
                    "Debe especificar un usuario válido para habilitar su acceso.");
        }
        targetUser.setActive(true);
    }

    @Override
    public boolean hasPermission(String permission) {
        if (!isActive() || permission == null || getRole() == null) {
            return false;
        }
        String normalized = permission.trim().toUpperCase();
        return switch (normalized) {
            case PERMISSION_MANAGE_USERS -> isDirector();
            case PERMISSION_VIEW_AUDIT -> getRole().canViewAuditLog();
            case PERMISSION_WRITE, PERMISSION_READ, PERMISSION_EXPORT_REPORTS, PERMISSION_ISSUE_DISPOSITIONS -> true;
            default -> false;
        };
    }

    @Override
    public List<Integer> getAllowedMenuOptions() {
        return isDirector() ? DIRECTOR_MENU_OPTIONS : LAWYER_MENU_OPTIONS;
    }

    @Override
    public String getRoleCapabilitiesSummary() {
        if (getRole() == Role.DIRECTOR) {
            return "Acceso total: gestión de usuarios/roles, casos, gastos, agenda, auditoría y reportes CSV.";
        }
        if (getRole() == Role.PARTNER) {
            return "Acceso operativo completo: gestión de casos, disposiciones, gastos, auditoría y reportes CSV.";
        }
        if (getRole() == Role.ASSOCIATE_LAWYER) {
            return "Gestión de casos asignados, disposiciones procesales, documentos, evidencias, gastos y reportes.";
        }
        return "Apoyo en gestión de casos, consulta de agenda, actualización de tareas, documentos y evidencias.";
    }

    @Override
    public String getDetails() {
        String roleText = (getRole() != null) ? getRole().getDisplayName() : "Sin rol";
        String statusText = isActive() ? "Activo" : "Inactivo";
        return String.format("ID: %d | Nombre: %-22s | Correo: %-26s | Rol: %-18s | Matrícula: %-14s | Estado: %s",
                getUserId(), getName(), getEmail(), roleText, licenseNumber, statusText);
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        if (position != null) {
            this.position = position.trim();
        }
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public void setLicenseNumber(String licenseNumber) {
        if (licenseNumber != null) {
            this.licenseNumber = licenseNumber.trim();
        }
    }
}
