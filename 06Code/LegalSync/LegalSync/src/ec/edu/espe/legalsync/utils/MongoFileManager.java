package ec.edu.espe.legalsync.utils;

import com.google.gson.Gson;
import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.DeadlineType;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Evidence;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalAssistant;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.Secretary;
import ec.edu.espe.legalsync.model.User;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cloud persistence manager for MongoDB Atlas implementing {@link LegalSyncStorage}.
 * Synchronizes all 12 required collections in {@code legalsync_db}:
 * {@code users}, {@code lawyers}, {@code legal_assistants}, {@code secretaries},
 * {@code clients}, {@code defendants}, {@code cases}, {@code expenses},
 * {@code deadlines}, {@code documents}, {@code evidences}, and
 * {@code audit_log}, while keeping automatic SRS R-003 seed initialization.
 *
 * @author CodeLex Team, ESPE
 */
public class MongoFileManager implements LegalSyncStorage, AutoCloseable {

    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_LAWYERS = "lawyers";
    public static final String COLLECTION_LEGAL_ASSISTANTS = "legal_assistants";
    public static final String COLLECTION_SECRETARIES = "secretaries";
    public static final String COLLECTION_CLIENTS = "clients";
    public static final String COLLECTION_DEFENDANTS = "defendants";
    public static final String COLLECTION_CASES = "cases";
    public static final String COLLECTION_EXPENSES = "expenses";
    public static final String COLLECTION_DEADLINES = "deadlines";
    public static final String COLLECTION_DOCUMENTS = "documents";
    public static final String COLLECTION_EVIDENCES = "evidences";
    public static final String COLLECTION_AUDIT_LOG = "audit_log";

    public static final List<String> ALL_COLLECTION_NAMES = List.of(
            COLLECTION_USERS,
            COLLECTION_LAWYERS,
            COLLECTION_LEGAL_ASSISTANTS,
            COLLECTION_SECRETARIES,
            COLLECTION_CLIENTS,
            COLLECTION_DEFENDANTS,
            COLLECTION_CASES,
            COLLECTION_EXPENSES,
            COLLECTION_DEADLINES,
            COLLECTION_DOCUMENTS,
            COLLECTION_EVIDENCES,
            COLLECTION_AUDIT_LOG
    );

    private final Path baseDirectory;
    private final Path reportsDirectory;
    private final MongoConnectionManager connectionManager;
    private final Gson gson;

    private final MongoRepository<User> userRepository;
    private final MongoRepository<Lawyer> lawyerRepository;
    private final MongoRepository<LegalAssistant> legalAssistantRepository;
    private final MongoRepository<Secretary> secretaryRepository;
    private final MongoRepository<Client> clientRepository;
    private final MongoRepository<Defendant> defendantRepository;
    private final MongoRepository<CaseFile> caseRepository;
    private final MongoRepository<Expense> expenseRepository;
    private final MongoRepository<Deadline> deadlineRepository;
    private final MongoRepository<ec.edu.espe.legalsync.model.Document> documentRepository;
    private final MongoRepository<Evidence> evidenceRepository;
    private final MongoRepository<AuditEntry> auditRepository;

    public MongoFileManager() throws PersistenceException {
        this(Path.of(""));
    }

    public MongoFileManager(Path baseDirectory) throws PersistenceException {
        this(baseDirectory, new MongoConnectionManager(baseDirectory));
    }

    public MongoFileManager(Path baseDirectory, MongoConnectionManager connectionManager) {
        this.baseDirectory = (baseDirectory != null) ? baseDirectory : Path.of("");
        this.reportsDirectory = this.baseDirectory.resolve(JsonFileManager.REPORTS_DIRECTORY);
        this.connectionManager = connectionManager;
        this.gson = JsonFileManager.createConfiguredGson();

        this.userRepository = new MongoRepository<>(connectionManager, COLLECTION_USERS, User.class, gson);
        this.lawyerRepository = new MongoRepository<>(connectionManager, COLLECTION_LAWYERS, Lawyer.class, gson);
        this.legalAssistantRepository = new MongoRepository<>(connectionManager, COLLECTION_LEGAL_ASSISTANTS, LegalAssistant.class, gson);
        this.secretaryRepository = new MongoRepository<>(connectionManager, COLLECTION_SECRETARIES, Secretary.class, gson);
        this.clientRepository = new MongoRepository<>(connectionManager, COLLECTION_CLIENTS, Client.class, gson);
        this.defendantRepository = new MongoRepository<>(connectionManager, COLLECTION_DEFENDANTS, Defendant.class, gson);
        this.caseRepository = new MongoRepository<>(connectionManager, COLLECTION_CASES, CaseFile.class, gson);
        this.expenseRepository = new MongoRepository<>(connectionManager, COLLECTION_EXPENSES, Expense.class, gson);
        this.deadlineRepository = new MongoRepository<>(connectionManager, COLLECTION_DEADLINES, Deadline.class, gson);
        this.documentRepository = new MongoRepository<>(connectionManager, COLLECTION_DOCUMENTS,
                ec.edu.espe.legalsync.model.Document.class, gson);
        this.evidenceRepository = new MongoRepository<>(connectionManager, COLLECTION_EVIDENCES, Evidence.class, gson);
        this.auditRepository = new MongoRepository<>(connectionManager, COLLECTION_AUDIT_LOG, AuditEntry.class, gson);
    }

    @Override
    public void initializeStorage() throws PersistenceException {
        ensureLocalReportsDirectory();
        connectionManager.ping();

        userRepository.initializeStorage();
        lawyerRepository.initializeStorage();
        legalAssistantRepository.initializeStorage();
        secretaryRepository.initializeStorage();
        clientRepository.initializeStorage();
        defendantRepository.initializeStorage();
        caseRepository.initializeStorage();
        expenseRepository.initializeStorage();
        deadlineRepository.initializeStorage();
        documentRepository.initializeStorage();
        evidenceRepository.initializeStorage();
        auditRepository.initializeStorage();

        userRepository.ensureUniqueIndex("email");
        userRepository.ensureUniqueIndex("userId");
        clientRepository.ensureUniqueIndex("clientId");
        clientRepository.ensureUniqueIndex("idNumber");
        caseRepository.ensureUniqueIndex("caseId");
        caseRepository.ensureUniqueIndex("docketNumber");

        seedInitialCloudDataIfEmpty();
    }

    private void seedInitialCloudDataIfEmpty() throws PersistenceException {
        List<User> existingUsers = userRepository.loadAll();
        if (existingUsers.isEmpty()) {
            existingUsers = JsonFileManager.createDefaultUsers();
            saveUsers(existingUsers);
        } else {
            boolean migratedPasswords = JsonFileManager.migratePlaintextPasswords(existingUsers);
            if (migratedPasswords) {
                saveUsers(existingUsers);
            } else if (lawyerRepository.countDocuments() == 0
                    || legalAssistantRepository.countDocuments() == 0
                    || secretaryRepository.countDocuments() == 0) {
                syncRoleSubCollectionsFromUsers(existingUsers);
            }
        }

        List<Client> existingClients = clientRepository.loadAll();
        List<CaseFile> existingCases = caseRepository.loadAll();
        if (existingClients.isEmpty() && existingCases.isEmpty()) {
            seedRealisticInitialDomainData(existingUsers);
        } else if (!existingCases.isEmpty()) {
            boolean migratedEmbeddedLawyers = false;
            for (CaseFile cf : existingCases) {
                if (cf != null) {
                    for (Lawyer assigned : cf.getAssignedLawyers()) {
                        if (assigned != null && assigned.getPassword() != null
                                && !assigned.getPassword().trim().isEmpty()
                                && !PasswordEncryptor.isEncrypted(assigned.getPassword())) {
                            assigned.setPassword(PasswordEncryptor.encrypt(assigned.getPassword().trim()));
                            migratedEmbeddedLawyers = true;
                        }
                    }
                }
            }
            if (migratedEmbeddedLawyers) {
                saveCases(existingCases);
            } else {
                syncCaseDerivedCollectionsIfEmpty(existingCases);
            }
        }

        if (auditRepository.countDocuments() == 0) {
            List<AuditEntry> initialAudit = List.of(
                    new AuditEntry(LocalDateTime.now(), JsonFileManager.DEFAULT_DIRECTOR_EMAIL,
                            Role.DIRECTOR, "INITIALIZE_MONGODB_ATLAS_12_COLLECTIONS", "N/A")
            );
            auditRepository.saveAll(initialAudit);
        }
    }

    private void seedRealisticInitialDomainData(List<User> users) throws PersistenceException {
        Lawyer director = findLawyerByRole(users, Role.DIRECTOR);
        Lawyer partner = findLawyerByRole(users, Role.PARTNER);
        if (partner == null) {
            partner = director;
        }

        Client client1 = new Client(1, "1715489632", "María José Peña", "0991234567",
                "mpena@correo.ec", "Av. 6 de Diciembre y Eloy Alfaro, Quito");
        Client client2 = new Client(2, "1790012345001", "Comercializadora El Niño S.A.", "0987654321",
                "legal@elnino.ec", "Calle España N12-45, Quito");
        saveClients(List.of(client1, client2));

        Defendant defendant1 = new Defendant(1, "1708899441", "Jorge Luis Ibáñez",
                "0994455667", "Sector Carcelén, Quito");
        Defendant defendant2 = new Defendant(2, "1722334455", "Transportes Rápidos Cía. Ltda.",
                "022456789", "Av. Maldonado, Quito");

        CaseFile case1 = new CaseFile(
                101, "17203-2026-00451", "Demanda de alimentos — Peña vs. Ibáñez",
                "Procedimiento Sumario", LegalCategory.FAMILY, Priority.HIGH,
                "Unidad Judicial de Familia, Niñez y Adolescencia Norte",
                CaseStatus.ACTIVE, LocalDate.of(2026, 10, 10),
                client1, defendant1, partner
        );
        CaseFile case2 = new CaseFile(
                102, "17230-2026-01109", "Reclamo laboral por despido intempestivo",
                "Procedimiento Sumario", LegalCategory.LABOR, Priority.MEDIUM,
                "Unidad Judicial de Trabajo con sede en Quito",
                CaseStatus.PASSIVE, LocalDate.of(2026, 9, 5),
                client2, defendant2, director
        );

        try {
            case1.addExpense(new Expense(1, 101, "Copias certificadas en notaría", 5.00, LocalDate.of(2026, 10, 12), false));
            case1.addExpense(new Expense(2, 101, "Tasa de citación judicial y movilización", 15.00, LocalDate.of(2026, 10, 15), false));
            case1.addExpense(new Expense(3, 101, "Honorario inicial por patrocinio legal", 120.00, LocalDate.of(2026, 10, 10), true));
            case2.addExpense(new Expense(4, 102, "Liquidación y cálculo actuarial", 45.00, LocalDate.of(2026, 9, 8), true));
        } catch (ValidationException e) {
            throw new PersistenceException("ERR-MONGO-SEED", "Error al generar gastos iniciales de demostración.", e);
        }

        case1.addDeadline(new Deadline(1, 101, "Audiencia única de alimentos",
                "Presentar rol de pagos y pliego de testigos",
                DeadlineType.HEARING, LocalDate.now().plusDays(15), "asistente@legalsync.ec", false));
        case1.addDeadline(new Deadline(2, 101, "Presentar escrito de anuncio probatorio",
                "Adjuntar certificados de nacimiento",
                DeadlineType.FILING, LocalDate.now().plusDays(5), "junior@legalsync.ec", false));
        case2.addDeadline(new Deadline(3, 102, "Revisión de archivo pasivo",
                "Verificar cumplimiento de acta de finiquito",
                DeadlineType.TASK, LocalDate.now().plusDays(30), "asistente@legalsync.ec", true));

        case1.addDocument(new ec.edu.espe.legalsync.model.Document(1, 101, "Demanda_Alimentos_Peña.pdf", "PDF",
                "C:\\expedientes\\101\\Demanda_Alimentos_Peña.pdf", LocalDate.of(2026, 10, 10)));
        case2.addDocument(new ec.edu.espe.legalsync.model.Document(2, 102, "Acta_Finiquito_Laboral.pdf", "PDF",
                "C:\\expedientes\\102\\Acta_Finiquito_Laboral.pdf", LocalDate.of(2026, 9, 6)));

        case1.addEvidence(new Evidence(1, 101, "Certificado de nacimiento y comprobante de ingresos",
                "DOCUMENTAL", "C:\\expedientes\\101\\evidencia_ingresos.pdf", LocalDate.of(2026, 10, 11)));
        case2.addEvidence(new Evidence(2, 102, "Historial de aportaciones IESS",
                "DOCUMENTAL", "C:\\expedientes\\102\\historial_iess.pdf", LocalDate.of(2026, 9, 7)));

        saveCases(List.of(case1, case2));

        List<AuditEntry> initialAudit = List.of(
                new AuditEntry(LocalDateTime.now().minusMinutes(2), director.getEmail(), Role.DIRECTOR,
                        "INITIALIZE_CLOUD_DATA_12_COLLECTIONS", "N/A"),
                new AuditEntry(LocalDateTime.now().minusMinutes(1), partner.getEmail(), Role.PARTNER,
                        "REGISTER_CASE [FAMILY | ACTIVE]", case1.getDocketNumber()),
                new AuditEntry(LocalDateTime.now(), director.getEmail(), Role.DIRECTOR,
                        "REGISTER_CASE [LABOR | PASSIVE]", case2.getDocketNumber())
        );
        saveAuditLog(initialAudit);
    }

    private void syncCaseDerivedCollectionsIfEmpty(List<CaseFile> existingCases) throws PersistenceException {
        if (defendantRepository.countDocuments() == 0
                || expenseRepository.countDocuments() == 0
                || deadlineRepository.countDocuments() == 0
                || documentRepository.countDocuments() == 0
                || evidenceRepository.countDocuments() == 0) {
            syncCaseDerivedCollections(existingCases);
        }
    }

    @Override
    public List<User> loadUsers() throws PersistenceException {
        List<User> users = userRepository.loadAll();
        if (users.isEmpty()) {
            users = JsonFileManager.createDefaultUsers();
            saveUsers(users);
        } else if (JsonFileManager.migratePlaintextPasswords(users)) {
            saveUsers(users);
        }
        return users;
    }

    @Override
    public void saveUsers(List<User> users) throws PersistenceException {
        userRepository.saveAll(users);
        syncRoleSubCollectionsFromUsers(users);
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
        return clientRepository.deleteOneByField("clientId", clientId);
    }

    @Override
    public List<CaseFile> loadCases() throws PersistenceException {
        return caseRepository.loadAll();
    }

    @Override
    public void saveCases(List<CaseFile> cases) throws PersistenceException {
        caseRepository.saveAll(cases);
        syncCaseDerivedCollections(cases);
    }

    @Override
    public List<AuditEntry> loadAuditLog() throws PersistenceException {
        return auditRepository.loadAll();
    }

    @Override
    public void saveAuditLog(List<AuditEntry> auditLog) throws PersistenceException {
        auditRepository.saveAll(auditLog);
    }

    public Map<String, Long> getCollectionDocumentCounts() throws PersistenceException {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put(COLLECTION_USERS, userRepository.countDocuments());
        counts.put(COLLECTION_LAWYERS, lawyerRepository.countDocuments());
        counts.put(COLLECTION_LEGAL_ASSISTANTS, legalAssistantRepository.countDocuments());
        counts.put(COLLECTION_SECRETARIES, secretaryRepository.countDocuments());
        counts.put(COLLECTION_CLIENTS, clientRepository.countDocuments());
        counts.put(COLLECTION_DEFENDANTS, defendantRepository.countDocuments());
        counts.put(COLLECTION_CASES, caseRepository.countDocuments());
        counts.put(COLLECTION_EXPENSES, expenseRepository.countDocuments());
        counts.put(COLLECTION_DEADLINES, deadlineRepository.countDocuments());
        counts.put(COLLECTION_DOCUMENTS, documentRepository.countDocuments());
        counts.put(COLLECTION_EVIDENCES, evidenceRepository.countDocuments());
        counts.put(COLLECTION_AUDIT_LOG, auditRepository.countDocuments());
        return counts;
    }

    public MongoConnectionManager getConnectionManager() {
        return connectionManager;
    }

    public Path getReportsDirectory() {
        return reportsDirectory;
    }

    public DataPersistence<User> getUserRepository() {
        return userRepository;
    }

    public DataPersistence<Lawyer> getLawyerRepository() {
        return lawyerRepository;
    }

    public DataPersistence<LegalAssistant> getLegalAssistantRepository() {
        return legalAssistantRepository;
    }

    public DataPersistence<Secretary> getSecretaryRepository() {
        return secretaryRepository;
    }

    public DataPersistence<Client> getClientRepository() {
        return clientRepository;
    }

    public DataPersistence<Defendant> getDefendantRepository() {
        return defendantRepository;
    }

    public DataPersistence<CaseFile> getCaseRepository() {
        return caseRepository;
    }

    public DataPersistence<Expense> getExpenseRepository() {
        return expenseRepository;
    }

    public DataPersistence<Deadline> getDeadlineRepository() {
        return deadlineRepository;
    }

    public DataPersistence<ec.edu.espe.legalsync.model.Document> getDocumentRepository() {
        return documentRepository;
    }

    public DataPersistence<Evidence> getEvidenceRepository() {
        return evidenceRepository;
    }

    public DataPersistence<AuditEntry> getAuditRepository() {
        return auditRepository;
    }

    @Override
    public void close() {
        connectionManager.close();
    }

    private void syncRoleSubCollectionsFromUsers(List<User> users) throws PersistenceException {
        List<Lawyer> lawyers = new ArrayList<>();
        List<LegalAssistant> assistants = new ArrayList<>();
        List<Secretary> secretaries = new ArrayList<>();
        if (users != null) {
            for (User user : users) {
                if (user instanceof Lawyer lawyer) {
                    lawyers.add(lawyer);
                } else if (user instanceof LegalAssistant assistant) {
                    assistants.add(assistant);
                } else if (user instanceof Secretary secretary) {
                    secretaries.add(secretary);
                }
            }
        }
        lawyerRepository.saveAllSanitized(lawyers, "password");
        legalAssistantRepository.saveAllSanitized(assistants, "password");
        secretaryRepository.saveAllSanitized(secretaries, "password");
    }

    private void syncCaseDerivedCollections(List<CaseFile> cases) throws PersistenceException {
        Map<String, Defendant> uniqueDefendants = new LinkedHashMap<>();
        List<Expense> allExpenses = new ArrayList<>();
        List<Deadline> allDeadlines = new ArrayList<>();
        List<ec.edu.espe.legalsync.model.Document> allDocuments = new ArrayList<>();
        List<Evidence> allEvidences = new ArrayList<>();

        if (cases != null) {
            for (CaseFile caseFile : cases) {
                if (caseFile == null) {
                    continue;
                }
                Defendant def = caseFile.getDefendant();
                if (def != null) {
                    String key = def.getDefendantId() + "|" + (def.getIdNumber() != null ? def.getIdNumber() : "");
                    uniqueDefendants.putIfAbsent(key, def);
                }
                allExpenses.addAll(caseFile.getExpenses());
                allDeadlines.addAll(caseFile.getDeadlines());
                for (ec.edu.espe.legalsync.model.Document doc : caseFile.getDocuments()) {
                    if (doc != null) {
                        if (caseFile.getCaseId() > 0 && doc.getCaseId() <= 0) {
                            doc.setCaseId(caseFile.getCaseId());
                        }
                        allDocuments.add(doc);
                    }
                }
                for (Evidence ev : caseFile.getEvidences()) {
                    if (ev != null) {
                        if (caseFile.getCaseId() > 0 && ev.getCaseId() <= 0) {
                            ev.setCaseId(caseFile.getCaseId());
                        }
                        allEvidences.add(ev);
                    }
                }
            }
        }

        defendantRepository.saveAll(new ArrayList<>(uniqueDefendants.values()));
        expenseRepository.saveAll(allExpenses);
        deadlineRepository.saveAll(allDeadlines);
        documentRepository.saveAll(allDocuments);
        evidenceRepository.saveAll(allEvidences);
    }

    private static Lawyer findLawyerByRole(List<User> users, Role targetRole) {
        for (User user : users) {
            if (user instanceof Lawyer lawyer && lawyer.getRole() == targetRole) {
                return lawyer;
            }
        }
        return JsonFileManager.createDefaultDirector();
    }

    private void ensureLocalReportsDirectory() throws PersistenceException {
        try {
            if (!Files.exists(reportsDirectory)) {
                Files.createDirectories(reportsDirectory);
            }
        } catch (IOException e) {
            throw new PersistenceException("ERR-DIR-INIT",
                    "No se pudo crear el directorio local de reportes CSV.", e);
        }
    }
}
