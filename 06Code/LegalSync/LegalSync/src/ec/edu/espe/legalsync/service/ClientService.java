package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.AuthenticationException;
import ec.edu.espe.legalsync.exception.EntityNotFoundException;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.exception.UnauthorizedActionException;
import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.utils.InputValidator;
import ec.edu.espe.legalsync.utils.LegalSyncStorage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Service managing full CRUD operations (Create, Read All / Find, Update,
 * Delete) for law-firm clients and case defendants (SRS FR-003). Enforces RBAC
 * write permissions, referential integrity against linked cases, audit logging,
 * and synchronization with MongoDB Atlas / JSON storage (BR-002).
 *
 * @author CodeLex Team, ESPE
 */
public class ClientService {

    private final LegalSyncStorage storage;
    private final AuthenticationService authService;
    private final AuditService auditService;
    private final List<Client> clients;

    public ClientService(LegalSyncStorage storage, AuthenticationService authService, AuditService auditService)
            throws PersistenceException {
        this.storage = storage;
        this.authService = authService;
        this.auditService = auditService;
        this.clients = new ArrayList<>(storage.loadClients());
    }

    public Client registerClient(String idNumber, String name, String phone, String email, String address)
            throws LegalSyncException {
        authService.requireWriteAccess();

        String safeIdNumber = InputValidator.validateEcuadorianIdNumber(idNumber);
        String safeName = InputValidator.validateSafeText(name, "Nombre / Razón Social", 120, true);
        String safePhone = InputValidator.validatePhone(phone, true);
        String safeEmail = InputValidator.validateEmail(email);
        String safeAddress = InputValidator.validateSafeText(
                address, "Dirección", InputValidator.MAX_ADDRESS_LENGTH, true);

        if (findClientByIdNumber(safeIdNumber) != null) {
            throw new ValidationException("ERR-DUPLICATE-CLIENT",
                    "Ya existe un cliente registrado con la cédula/RUC: " + safeIdNumber);
        }

        int nextId = generateNextClientId();
        Client client = new Client(nextId, safeIdNumber, safeName, safePhone, safeEmail, safeAddress);
        client.validate();

        clients.add(client);
        storage.saveClients(clients);
        auditService.recordAction(authService.getCurrentUser(),
                "REGISTER_CLIENT -> " + client.getName(), "CLIENT-" + client.getClientId());
        return client;
    }

    public Client updateClient(int clientId, String name, String phone, String email, String address)
            throws LegalSyncException {
        authService.requireWriteAccess();

        Client client = findClientById(clientId);
        if (client == null) {
            throw new EntityNotFoundException("ERR-CLIENT-NOT-FOUND",
                    "No se encontró el cliente con ID " + clientId + ".");
        }

        String safeName = (name != null && !name.trim().isEmpty())
                ? InputValidator.validateSafeText(name, "Nombre / Razón Social", 120, true) : null;
        String safePhone = (phone != null && !phone.trim().isEmpty())
                ? InputValidator.validatePhone(phone, true) : null;
        String safeEmail = (email != null && !email.trim().isEmpty())
                ? InputValidator.validateEmail(email) : null;
        String safeAddress = (address != null && !address.trim().isEmpty())
                ? InputValidator.validateSafeText(address, "Dirección", InputValidator.MAX_ADDRESS_LENGTH, true) : null;

        client.updateProfile(safeName, safePhone, safeEmail, safeAddress);
        client.validate();

        storage.saveClients(clients);
        auditService.recordAction(authService.getCurrentUser(),
                "UPDATE_CLIENT -> " + client.getName(), "CLIENT-" + client.getClientId());
        return client;
    }

    /**
     * Deletes a client by ID after verifying RBAC write permissions and
     * checking that no active or historical case files reference the client.
     * Removes the document from the underlying storage ({@code clients}
     * collection in MongoDB Atlas or {@code clients.json}) and records an
     * audit entry.
     *
     * @param actor authenticated user performing the deletion
     * @param clientId unique client identifier to delete
     * @param existingCases current case files used to verify referential integrity
     * @return {@code true} when the client is deleted
     * @throws LegalSyncException on RBAC denial, missing client, or linked cases
     */
    public boolean deleteClient(User actor, int clientId, List<CaseFile> existingCases)
            throws LegalSyncException {
        User effectiveActor = (actor != null) ? actor : authService.getCurrentUser();
        if (effectiveActor == null) {
            throw new AuthenticationException("ERR-AUTH-REQUIRED",
                    "Debe iniciar sesión para eliminar un cliente.");
        }
        if (!effectiveActor.isActive()) {
            throw new UnauthorizedActionException("ERR-ACCOUNT-DISABLED",
                    "Acceso denegado: la cuenta del usuario se encuentra deshabilitada.");
        }
        if (!effectiveActor.hasPermission(Permissible.PERMISSION_WRITE)) {
            String roleName = (effectiveActor.getRole() != null)
                    ? effectiveActor.getRole().getDisplayName() : "Actual";
            throw new UnauthorizedActionException("ERR-ROLE-READONLY",
                    "Acceso denegado: el rol '" + roleName
                    + "' tiene permisos estrictamente de solo lectura y no puede eliminar clientes.");
        }
        if (clientId <= 0) {
            throw new ValidationException("ERR-CLIENT-ID",
                    "El identificador del cliente debe ser mayor que cero.");
        }

        Client target = findClientById(clientId);
        if (target == null) {
            throw new EntityNotFoundException("ERR-CLIENT-NOT-FOUND",
                    "No se encontró el cliente con ID " + clientId + ".");
        }

        if (existingCases != null) {
            List<String> linkedDockets = new ArrayList<>();
            for (CaseFile caseFile : existingCases) {
                if (caseFile != null && caseFile.getClient() != null) {
                    Client caseClient = caseFile.getClient();
                    boolean sameId = caseClient.getClientId() == clientId;
                    boolean sameIdNumber = target.getIdNumber() != null
                            && !target.getIdNumber().isEmpty()
                            && target.getIdNumber().equalsIgnoreCase(caseClient.getIdNumber());
                    if (sameId || sameIdNumber) {
                        linkedDockets.add(caseFile.getDocketNumber());
                    }
                }
            }
            if (!linkedDockets.isEmpty()) {
                throw new ValidationException("ERR-CLIENT-HAS-CASES",
                        "No se puede eliminar al cliente '" + target.getName()
                        + "' porque tiene expedientes judiciales vinculados ("
                        + String.join(", ", linkedDockets) + ").");
            }
        }

        clients.removeIf(c -> c.getClientId() == clientId);
        storage.deleteClient(clientId);
        auditService.recordAction(effectiveActor,
                "DELETE_CLIENT -> " + target.getName() + " [" + target.getIdNumber() + "]",
                "CLIENT-" + clientId);
        return true;
    }

    public Defendant createValidatedDefendant(int defendantId, String idNumber, String name,
            String contactInfo, String address) throws LegalSyncException {
        authService.requireWriteAccess();
        String safeIdNumber = InputValidator.validateEcuadorianIdNumber(idNumber);
        String safeName = InputValidator.validateSafeText(name, "Nombre del demandado", 120, true);
        String safeContact = InputValidator.validateSafeText(contactInfo, "Teléfono / Contacto", 120, false);
        String safeAddress = InputValidator.validateSafeText(
                address, "Dirección del demandado", InputValidator.MAX_ADDRESS_LENGTH, false);
        int safeId = (defendantId > 0) ? defendantId : 1;
        Defendant defendant = new Defendant(safeId, safeIdNumber, safeName, safeContact, safeAddress);
        defendant.validate();
        return defendant;
    }

    public Client findClientById(int clientId) {
        for (Client client : clients) {
            if (client.getClientId() == clientId) {
                return client;
            }
        }
        return null;
    }

    public Client findClientByIdNumber(String idNumber) {
        if (idNumber == null || idNumber.trim().isEmpty()) {
            return null;
        }
        String normalized = idNumber.trim();
        for (Client client : clients) {
            if (client.getIdNumber().equalsIgnoreCase(normalized)) {
                return client;
            }
        }
        return null;
    }

    /**
     * Searches clients by exact numeric ID, ID number (Cédula/RUC), full name,
     * or email address. Returns all clients when the query is null or blank.
     *
     * @param query search term
     * @return unmodifiable list of matching clients
     */
    public List<Client> searchClients(String query) {
        if (query == null || query.trim().isEmpty()) {
            return getAllClients();
        }
        String raw = query.trim();
        String normalized = raw.startsWith("#") ? raw.substring(1).trim() : raw;
        String lower = normalized.toLowerCase(Locale.ROOT);

        boolean explicitIdPrefix = raw.startsWith("#");
        Integer numericId = null;
        try {
            numericId = Integer.valueOf(normalized);
        } catch (NumberFormatException ignored) {
            // Query is non-numeric text
        }

        List<Client> matches = new ArrayList<>();
        for (Client client : clients) {
            if (explicitIdPrefix && numericId != null) {
                if (client.getClientId() == numericId) {
                    matches.add(client);
                }
                continue;
            }
            boolean idMatch = (numericId != null && client.getClientId() == numericId);
            boolean allowPartialIdNumber = (numericId == null || normalized.length() >= 4);
            boolean idNumMatch = client.getIdNumber() != null
                    && (allowPartialIdNumber
                            ? client.getIdNumber().toLowerCase(Locale.ROOT).contains(lower)
                            : client.getIdNumber().equalsIgnoreCase(normalized));
            boolean nameMatch = client.getName() != null
                    && client.getName().toLowerCase(Locale.ROOT).contains(lower);
            boolean emailMatch = client.getEmail() != null
                    && client.getEmail().toLowerCase(Locale.ROOT).contains(lower);
            if (idMatch || idNumMatch || nameMatch || emailMatch) {
                matches.add(client);
            }
        }
        return Collections.unmodifiableList(matches);
    }

    public List<Client> getAllClients() {
        return Collections.unmodifiableList(clients);
    }

    private int generateNextClientId() {
        int maxId = 0;
        for (Client client : clients) {
            if (client.getClientId() > maxId) {
                maxId = client.getClientId();
            }
        }
        return maxId + 1;
    }
}
