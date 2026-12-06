package ec.edu.espe.legalsync.utils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalAssistant;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.Secretary;
import ec.edu.espe.legalsync.model.User;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Concrete JSON persistence manager implementing {@link LegalSyncStorage}.
 * Uses Gson with explicit UTF-8 encoding, pretty-printing, JDK 24 safe
 * {@code java.time} adapters, polymorphic {@link User} serialization, and
 * automatic first-run / corruption recovery with verifiable default accounts
 * (SRS NFR-002, INT-002, R-003).
 *
 * @author CodeLex Team, ESPE
 */
public class JsonFileManager implements LegalSyncStorage {

    public static final String DATA_DIRECTORY = "data";
    public static final String REPORTS_DIRECTORY = "reports";
    public static final String USERS_FILE = "users.json";
    public static final String CLIENTS_FILE = "clients.json";
    public static final String CASES_FILE = "cases.json";
    public static final String AUDIT_FILE = "audit_log.json";

    public static final String DEFAULT_DIRECTOR_NAME = "Director Principal";
    public static final String DEFAULT_DIRECTOR_EMAIL = "director@legalsync.ec";
    public static final String DEFAULT_DIRECTOR_PASSWORD = "admin123";
    public static final String DEFAULT_DIRECTOR_LICENSE = "MAT-17-2026-001";

    private static final Type USER_LIST_TYPE = new TypeToken<List<User>>() { }.getType();
    private static final Type CLIENT_LIST_TYPE = new TypeToken<List<Client>>() { }.getType();
    private static final Type CASE_LIST_TYPE = new TypeToken<List<CaseFile>>() { }.getType();
    private static final Type AUDIT_LIST_TYPE = new TypeToken<List<AuditEntry>>() { }.getType();

    private final Path baseDirectory;
    private final Path dataDirectory;
    private final Path reportsDirectory;
    private final Gson gson;

    private final DataPersistence<User> userRepository;
    private final DataPersistence<Client> clientRepository;
    private final DataPersistence<CaseFile> caseRepository;
    private final DataPersistence<AuditEntry> auditRepository;

    public JsonFileManager() {
        this(Path.of(""));
    }

    public JsonFileManager(Path baseDirectory) {
        this.baseDirectory = (baseDirectory != null) ? baseDirectory : Path.of("");
        this.dataDirectory = this.baseDirectory.resolve(DATA_DIRECTORY);
        this.reportsDirectory = this.baseDirectory.resolve(REPORTS_DIRECTORY);
        this.gson = createConfiguredGson();

        this.userRepository = new JsonRepository<>(dataDirectory.resolve(USERS_FILE), USER_LIST_TYPE, gson);
        this.clientRepository = new JsonRepository<>(dataDirectory.resolve(CLIENTS_FILE), CLIENT_LIST_TYPE, gson);
        this.caseRepository = new JsonRepository<>(dataDirectory.resolve(CASES_FILE), CASE_LIST_TYPE, gson);
        this.auditRepository = new JsonRepository<>(dataDirectory.resolve(AUDIT_FILE), AUDIT_LIST_TYPE, gson);
    }

    /**
     * Builds the shared Gson instance configured for JDK 24 compatibility.
     *
     * @return configured Gson instance
     */
    public static Gson createConfiguredGson() {
        return new GsonBuilder()
                .setPrettyPrinting()
                .disableHtmlEscaping()
                .registerTypeAdapter(LocalDate.class, new LocalDateAdapter())
                .registerTypeAdapter(LocalDateTime.class, new LocalDateTimeAdapter())
                .registerTypeHierarchyAdapter(User.class, new UserTypeAdapter())
                .create();
    }

    @Override
    public void initializeStorage() throws PersistenceException {
        try {
            if (!Files.exists(dataDirectory)) {
                Files.createDirectories(dataDirectory);
            }
            if (!Files.exists(reportsDirectory)) {
                Files.createDirectories(reportsDirectory);
            }
        } catch (IOException e) {
            throw new PersistenceException("ERR-DIR-INIT",
                    "No se pudieron crear los directorios de datos y reportes.", e);
        }

        userRepository.initializeStorage();
        clientRepository.initializeStorage();
        caseRepository.initializeStorage();
        auditRepository.initializeStorage();

        ensureDefaultUserAccounts();
    }

    private void ensureDefaultUserAccounts() throws PersistenceException {
        List<User> existingUsers = userRepository.loadAll();
        if (existingUsers.isEmpty()) {
            userRepository.saveAll(createDefaultUsers());
        } else if (migratePlaintextPasswords(existingUsers)) {
            userRepository.saveAll(existingUsers);
        }
    }

    /**
     * Migrates any legacy plain-text passwords in the given user list to their
     * 64-character SHA-256 hexadecimal hashes in place.
     *
     * @param users list of loaded user accounts
     * @return {@code true} if at least one password was migrated and must be persisted
     */
    public static boolean migratePlaintextPasswords(List<User> users) {
        if (users == null || users.isEmpty()) {
            return false;
        }
        boolean migrated = false;
        for (User user : users) {
            if (user != null && user.getPassword() != null && !user.getPassword().trim().isEmpty()
                    && !PasswordEncryptor.isEncrypted(user.getPassword())) {
                user.setPassword(PasswordEncryptor.encrypt(user.getPassword().trim()));
                migrated = true;
            }
        }
        return migrated;
    }

    public static Lawyer createDefaultDirector() {
        return new Lawyer(
                1,
                DEFAULT_DIRECTOR_NAME,
                DEFAULT_DIRECTOR_EMAIL,
                PasswordEncryptor.encrypt(DEFAULT_DIRECTOR_PASSWORD),
                Role.DIRECTOR,
                true,
                Role.DIRECTOR.getDisplayName(),
                DEFAULT_DIRECTOR_LICENSE
        );
    }

    public static List<User> createDefaultUsers() {
        String defaultEncryptedPassword = PasswordEncryptor.encrypt(DEFAULT_DIRECTOR_PASSWORD);
        List<User> defaultUsers = new ArrayList<>();
        defaultUsers.add(createDefaultDirector());
        defaultUsers.add(new Lawyer(2, "Dra. Verónica Núñez", "socia@legalsync.ec", defaultEncryptedPassword,
                Role.PARTNER, true, "Socia Principal", "MAT-17-2021-088"));
        defaultUsers.add(new Lawyer(3, "Abg. Carlos Mendoza", "asociado@legalsync.ec", defaultEncryptedPassword,
                Role.ASSOCIATE_LAWYER, true, "Abogado Asociado", "MAT-17-2022-114"));
        defaultUsers.add(new Lawyer(4, "Abg. Mateo Paredes", "junior@legalsync.ec", defaultEncryptedPassword,
                Role.JUNIOR_LAWYER, true, "Abogado Junior", "MAT-17-2024-205"));
        defaultUsers.add(new LegalAssistant(5, "Andrés Peña", "asistente@legalsync.ec", defaultEncryptedPassword,
                true, "Unidad Judicial de Familia, Niñez y Adolescencia"));
        defaultUsers.add(new Secretary(6, "Sofía Álava", "secretaria@legalsync.ec", defaultEncryptedPassword,
                true, "Recepción, Agenda y Facturación"));
        return defaultUsers;
    }

    @Override
    public List<User> loadUsers() throws PersistenceException {
        List<User> users = userRepository.loadAll();
        if (users.isEmpty()) {
            users = createDefaultUsers();
            userRepository.saveAll(users);
        } else if (migratePlaintextPasswords(users)) {
            userRepository.saveAll(users);
        }
        return users;
    }

    @Override
    public void saveUsers(List<User> users) throws PersistenceException {
        userRepository.saveAll(users);
    }

    @Override
    public List<Client> loadClients() throws PersistenceException {
        return clientRepository.loadAll();
    }

    @Override
    public void saveClients(List<Client> clients) throws PersistenceException {
        clientRepository.saveAll(clients);
    }

    @Override
    public boolean deleteClient(int clientId) throws PersistenceException {
        List<Client> clients = new ArrayList<>(clientRepository.loadAll());
        boolean removed = clients.removeIf(client -> client != null && client.getClientId() == clientId);
        if (removed) {
            clientRepository.saveAll(clients);
        }
        return removed;
    }

    @Override
    public List<CaseFile> loadCases() throws PersistenceException {
        return caseRepository.loadAll();
    }

    @Override
    public void saveCases(List<CaseFile> cases) throws PersistenceException {
        caseRepository.saveAll(cases);
    }

    @Override
    public List<AuditEntry> loadAuditLog() throws PersistenceException {
        return auditRepository.loadAll();
    }

    @Override
    public void saveAuditLog(List<AuditEntry> auditLog) throws PersistenceException {
        auditRepository.saveAll(auditLog);
    }

    public Path getBaseDirectory() {
        return baseDirectory;
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    public Path getReportsDirectory() {
        return reportsDirectory;
    }

    public DataPersistence<User> getUserRepository() {
        return userRepository;
    }

    public DataPersistence<Client> getClientRepository() {
        return clientRepository;
    }

    public DataPersistence<CaseFile> getCaseRepository() {
        return caseRepository;
    }

    public DataPersistence<AuditEntry> getAuditRepository() {
        return auditRepository;
    }

    public Gson getGson() {
        return gson;
    }
}
