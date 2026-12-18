package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.AuthenticationException;
import ec.edu.espe.legalsync.exception.EntityNotFoundException;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.exception.UnauthorizedActionException;
import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalAssistant;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.Secretary;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.utils.InputValidator;
import ec.edu.espe.legalsync.utils.JsonFileManager;
import ec.edu.espe.legalsync.utils.LegalSyncStorage;
import ec.edu.espe.legalsync.utils.PasswordEncryptor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * Service handling authentication, credential security (SHA-256 + brute-force
 * lockout + live Atlas refresh), and DIRECTOR-exclusive role/account
 * administration across the 6-tier hierarchy (SRS FR-001, FR-002, BR-001,
 * BR-002, R-002).
 *
 * @author CodeLex Team, ESPE
 */
public class AuthenticationService {

    public static final int MAX_FAILED_LOGIN_ATTEMPTS = 5;
    public static final long LOCKOUT_DURATION_SECONDS = 30L;

    private final LegalSyncStorage storage;
    private final AuditService auditService;
    private final List<User> users;
    private User currentUser;

    private LongSupplier clockMillis = System::currentTimeMillis;
    private int consecutiveFailedAttempts = 0;
    private long lockoutUntilEpochMillis = 0L;

    public AuthenticationService(LegalSyncStorage storage, AuditService auditService) throws PersistenceException {
        this.storage = storage;
        this.auditService = auditService;
        this.users = new ArrayList<>();
        refreshUsersFromStorage();
        this.currentUser = null;
    }

    /**
     * Reloads user accounts live from the configured {@link LegalSyncStorage}
     * (MongoDB Atlas {@code users} collection or local JSON), migrating any
     * legacy plain-text passwords in place.
     *
     * @throws PersistenceException if storage cannot be queried
     */
    public final void refreshUsersFromStorage() throws PersistenceException {
        List<User> liveUsers = new ArrayList<>(storage.loadUsers());
        if (JsonFileManager.migratePlaintextPasswords(liveUsers)) {
            storage.saveUsers(liveUsers);
        }
        this.users.clear();
        this.users.addAll(liveUsers);
    }

    public User login(String email, String password) throws LegalSyncException {
        long remainingLockSeconds = getRemainingLockoutSeconds();
        if (remainingLockSeconds > 0) {
            throw new AuthenticationException("ERR-LOGIN-LOCKED",
                    "Acceso bloqueado temporalmente por seguridad. Intente nuevamente en "
                    + remainingLockSeconds + " segundos.");
        }

        if (email == null || email.trim().isEmpty()) {
            throw new AuthenticationException("ERR-EMAIL-EMPTY", "Debe ingresar un correo electrónico registrado.");
        }
        if (password == null || password.isEmpty()) {
            throw new AuthenticationException("ERR-PASSWORD-EMPTY", "Debe ingresar su contraseña.");
        }

        String cleanEmail = InputValidator.validateEmail(email);
        InputValidator.validatePasswordSafety(password, "Contraseña", true);

        // Live query against MongoDB Atlas / JSON before verifying credentials
        refreshUsersFromStorage();

        User found = findUserByEmail(cleanEmail);
        if (found == null) {
            registerFailedAttempt(cleanEmail, null);
            throw new AuthenticationException("ERR-INVALID-CREDENTIALS",
                    "Credenciales incorrectas. Verifique su correo y contraseña.");
        }
        if (!found.isActive()) {
            registerFailedAttempt(cleanEmail, found.getRole());
            throw new AuthenticationException("ERR-ACCOUNT-DISABLED",
                    "Acceso denegado: la cuenta se encuentra deshabilitada por el Director Principal.");
        }
        if (!PasswordEncryptor.matches(password, found.getPassword()) || !found.login(cleanEmail, password)) {
            registerFailedAttempt(cleanEmail, found.getRole());
            throw new AuthenticationException("ERR-INVALID-CREDENTIALS",
                    "Credenciales incorrectas. Verifique su correo y contraseña.");
        }

        this.consecutiveFailedAttempts = 0;
        this.lockoutUntilEpochMillis = 0L;
        this.currentUser = found;
        auditService.recordAction(found, "USER_LOGIN", "N/A");
        return found;
    }

    private void registerFailedAttempt(String attemptedEmail, Role role) throws LegalSyncException {
        consecutiveFailedAttempts++;
        if (consecutiveFailedAttempts >= MAX_FAILED_LOGIN_ATTEMPTS) {
            long now = clockMillis.getAsLong();
            lockoutUntilEpochMillis = now + (LOCKOUT_DURATION_SECONDS * 1000L);
            consecutiveFailedAttempts = 0;
            auditService.recordSecurityEvent(
                    attemptedEmail,
                    role,
                    "LOGIN_LOCKOUT (" + MAX_FAILED_LOGIN_ATTEMPTS + " intentos fallidos - "
                    + LOCKOUT_DURATION_SECONDS + "s)",
                    "AUTH"
            );
            throw new AuthenticationException("ERR-LOGIN-LOCKED",
                    "Demasiados intentos fallidos consecutivos (" + MAX_FAILED_LOGIN_ATTEMPTS
                    + "). Inicio de sesión bloqueado durante " + LOCKOUT_DURATION_SECONDS + " segundos.");
        }
    }

    public long getRemainingLockoutSeconds() {
        if (lockoutUntilEpochMillis <= 0L) {
            return 0L;
        }
        long diffMillis = lockoutUntilEpochMillis - clockMillis.getAsLong();
        if (diffMillis <= 0L) {
            lockoutUntilEpochMillis = 0L;
            return 0L;
        }
        return (diffMillis + 999L) / 1000L;
    }

    public boolean isLoginLocked() {
        return getRemainingLockoutSeconds() > 0L;
    }

    public int getConsecutiveFailedAttempts() {
        return consecutiveFailedAttempts;
    }

    public void setClockMillis(LongSupplier clockMillis) {
        this.clockMillis = (clockMillis != null) ? clockMillis : System::currentTimeMillis;
    }

    public void logout() throws PersistenceException {
        if (currentUser != null) {
            User closing = currentUser;
            closing.logout();
            currentUser = null;
            auditService.recordAction(closing, "USER_LOGOUT", "N/A");
        }
    }

    public void changePassword(String oldPassword, String newPassword) throws LegalSyncException {
        User activeUser = requireAuthenticated();
        InputValidator.validatePasswordSafety(newPassword, "Nueva contraseña", true);
        if (newPassword == null || newPassword.trim().length() < 4) {
            throw new ValidationException("ERR-WEAK-PASSWORD",
                    "La nueva contraseña debe tener al menos 4 caracteres.");
        }
        if (!activeUser.changePassword(oldPassword, newPassword.trim())) {
            throw new AuthenticationException("ERR-WRONG-PASSWORD",
                    "La contraseña actual ingresada es incorrecta.");
        }
        storage.saveUsers(users);
        auditService.recordAction(activeUser, "PASSWORD_CHANGED", "N/A");
    }

    public User registerOrUpdateUser(String name, String email, String password, Role role,
            boolean active, String extraDetail) throws LegalSyncException {
        Lawyer director = requireDirector();
        String cleanEmail = InputValidator.validateEmail(email);
        if (role == null) {
            throw new ValidationException("ERR-INVALID-ROLE", "Debe especificar un rol válido.");
        }
        String safeExtra = InputValidator.validateSafeText(
                extraDetail, "Detalle profesional", InputValidator.DEFAULT_MAX_TEXT_LENGTH, false);
        InputValidator.validatePasswordSafety(password, "Contraseña", false);

        for (int i = 0; i < users.size(); i++) {
            User existing = users.get(i);
            if (existing.getEmail().equalsIgnoreCase(cleanEmail)) {
                if (existing.getEmail().equalsIgnoreCase(director.getEmail()) && !active) {
                    throw new ValidationException("ERR-SELF-DISABLE",
                            "El Director Principal no puede deshabilitar su propia cuenta activa.");
                }
                String finalName = (name != null && !name.trim().isEmpty())
                        ? InputValidator.validateSafeText(name, "Nombre completo", 100, true)
                        : existing.getName();
                String finalPass = (password != null && !password.trim().isEmpty())
                        ? PasswordEncryptor.encrypt(password.trim())
                        : PasswordEncryptor.encrypt(existing.getPassword());
                User rebuilt = instantiateUser(
                        existing.getUserId(), finalName, existing.getEmail(), finalPass, role, active, safeExtra);
                rebuilt.validate();
                users.set(i, rebuilt);
                if (currentUser != null && currentUser.getUserId() == rebuilt.getUserId()) {
                    currentUser = rebuilt;
                }
                storage.saveUsers(users);
                auditService.recordAction(director,
                        "UPDATE_USER_ROLE -> " + cleanEmail + " [" + role.name() + ", active=" + active + "]", "N/A");
                return rebuilt;
            }
        }

        String safeName = InputValidator.validateSafeText(name, "Nombre completo", 100, true);
        InputValidator.validatePasswordSafety(password, "Contraseña", true);
        if (password == null || password.trim().isEmpty()) {
            throw new ValidationException("ERR-REQUIRED-FIELD",
                    "El campo 'Contraseña' es obligatorio y no puede quedar vacío.");
        }
        int nextId = generateNextUserId();
        String encryptedPassword = PasswordEncryptor.encrypt(password.trim());
        User created = instantiateUser(nextId, safeName, cleanEmail, encryptedPassword, role, active, safeExtra);
        created.validate();
        users.add(created);
        storage.saveUsers(users);
        auditService.recordAction(director, "CREATE_USER -> " + cleanEmail + " [" + role.name() + "]", "N/A");
        return created;
    }

    public User assignUserRole(String targetEmail, Role newRole) throws LegalSyncException {
        Lawyer director = requireDirector();
        String cleanEmail = InputValidator.validateEmail(targetEmail);
        if (newRole == null) {
            throw new ValidationException("ERR-INVALID-ROLE", "Debe seleccionar un rol válido.");
        }
        int index = findUserIndexByEmail(cleanEmail);
        if (index < 0) {
            throw new EntityNotFoundException("ERR-USER-NOT-FOUND",
                    "No se encontró un usuario registrado con el correo: " + cleanEmail);
        }
        User target = users.get(index);
        director.assignUserRole(target, newRole);
        User polymorphicUpdated = instantiateUser(
                target.getUserId(), target.getName(), target.getEmail(), target.getPassword(),
                newRole, target.isActive(), extractExtraDetail(target)
        );
        users.set(index, polymorphicUpdated);
        if (currentUser != null && currentUser.getUserId() == polymorphicUpdated.getUserId()) {
            currentUser = polymorphicUpdated;
        }
        storage.saveUsers(users);
        auditService.recordAction(director,
                "ASSIGN_USER_ROLE -> " + polymorphicUpdated.getEmail() + " [" + newRole.name() + "]", "N/A");
        return polymorphicUpdated;
    }

    public void setUserActiveStatus(String targetEmail, boolean active) throws LegalSyncException {
        Lawyer director = requireDirector();
        String cleanEmail = InputValidator.validateEmail(targetEmail);
        User target = findUserByEmail(cleanEmail);
        if (target == null) {
            throw new EntityNotFoundException("ERR-USER-NOT-FOUND",
                    "No se encontró un usuario registrado con el correo: " + cleanEmail);
        }
        if (target.getEmail().equalsIgnoreCase(director.getEmail()) && !active) {
            throw new ValidationException("ERR-SELF-DISABLE",
                    "El Director Principal no puede deshabilitar su propia cuenta activa.");
        }
        if (active) {
            director.enableUserAccess(target);
        } else {
            director.restrictUserAccess(target);
        }
        storage.saveUsers(users);
        auditService.recordAction(director,
                (active ? "ENABLE_USER -> " : "DISABLE_USER -> ") + target.getEmail(), "N/A");
    }

    public User requireAuthenticated() throws AuthenticationException {
        if (currentUser == null) {
            throw new AuthenticationException("ERR-AUTH-REQUIRED",
                    "Debe iniciar sesión para ejecutar esta operación.");
        }
        return currentUser;
    }

    public void requirePermission(String permission, String deniedMessage) throws LegalSyncException {
        User user = requireAuthenticated();
        if (!user.hasPermission(permission)) {
            throw new UnauthorizedActionException("ERR-UNAUTHORIZED", deniedMessage);
        }
    }

    public void requireWriteAccess() throws LegalSyncException {
        User user = requireAuthenticated();
        if (!user.hasPermission(Permissible.PERMISSION_WRITE)) {
            String roleName = (user.getRole() != null) ? user.getRole().getDisplayName() : "Actual";
            throw new UnauthorizedActionException("ERR-ROLE-READONLY",
                    "Acceso denegado: el rol '" + roleName + "' tiene permisos estrictamente de solo lectura.");
        }
    }

    public Lawyer requireDirector() throws LegalSyncException {
        User user = requireAuthenticated();
        if (!(user instanceof Lawyer lawyer) || !lawyer.isDirector()
                || !user.hasPermission(Permissible.PERMISSION_MANAGE_USERS)) {
            throw new UnauthorizedActionException("ERR-DIRECTOR-ONLY",
                    "Acceso denegado: solo el Director Principal (DIRECTOR) puede gestionar usuarios y roles.");
        }
        return lawyer;
    }

    public User findUserByEmail(String email) {
        int idx = findUserIndexByEmail(email);
        return (idx >= 0) ? users.get(idx) : null;
    }

    public List<User> getAllUsers() {
        return Collections.unmodifiableList(users);
    }

    public List<User> getActiveUsers() {
        List<User> activeList = new ArrayList<>();
        for (User user : users) {
            if (user.isActive()) {
                activeList.add(user);
            }
        }
        return Collections.unmodifiableList(activeList);
    }

    public List<Lawyer> getLawyers() {
        List<Lawyer> lawyers = new ArrayList<>();
        for (User user : users) {
            if (user instanceof Lawyer lawyer && lawyer.isActive()) {
                lawyers.add(lawyer);
            }
        }
        return Collections.unmodifiableList(lawyers);
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public void setCurrentUser(User currentUser) {
        this.currentUser = currentUser;
    }

    private int findUserIndexByEmail(String email) {
        if (email == null) {
            return -1;
        }
        String normalized = email.trim();
        for (int i = 0; i < users.size(); i++) {
            if (users.get(i).getEmail().equalsIgnoreCase(normalized)) {
                return i;
            }
        }
        return -1;
    }

    private int generateNextUserId() {
        int maxId = 0;
        for (User user : users) {
            if (user.getUserId() > maxId) {
                maxId = user.getUserId();
            }
        }
        return maxId + 1;
    }

    private static User instantiateUser(int userId, String name, String email, String password,
            Role role, boolean active, String extraDetail) {
        String safeExtra = (extraDetail != null) ? extraDetail.trim() : "";
        if (role == Role.LEGAL_ASSISTANT) {
            String unit = safeExtra.isEmpty() ? "Unidad Judicial General" : safeExtra;
            return new LegalAssistant(userId, name, email, password, active, unit);
        }
        if (role == Role.SECRETARY) {
            String area = safeExtra.isEmpty() ? "Recepción y Secretaría" : safeExtra;
            return new Secretary(userId, name, email, password, active, area);
        }
        String license = safeExtra.isEmpty() ? "MAT-PENDIENTE" : safeExtra;
        return new Lawyer(userId, name, email, password, role, active, role.getDisplayName(), license);
    }

    private static String extractExtraDetail(User user) {
        if (user instanceof Lawyer lawyer) {
            return lawyer.getLicenseNumber();
        }
        if (user instanceof LegalAssistant assistant) {
            return assistant.getJudicialUnit();
        }
        if (user instanceof Secretary secretary) {
            return secretary.getOfficeArea();
        }
        return "";
    }
}
