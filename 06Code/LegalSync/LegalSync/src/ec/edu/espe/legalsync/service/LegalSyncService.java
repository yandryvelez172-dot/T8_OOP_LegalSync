package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseFileData;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.DeadlineType;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Document;
import ec.edu.espe.legalsync.model.Evidence;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.utils.ConsoleInputValidator;
import ec.edu.espe.legalsync.utils.CsvReportGenerator;
import ec.edu.espe.legalsync.utils.JsonFileManager;
import ec.edu.espe.legalsync.utils.LegalSyncStorage;
import ec.edu.espe.legalsync.utils.ReportExporter;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * Application facade coordinating the modular LegalSync business services
 * ({@link AuthenticationService}, {@link ClientService}, {@link CaseService},
 * {@link SearchEngine}, {@link AuditService}, and {@link ReportService}).
 *
 * @author CodeLex Team, ESPE
 */
public class LegalSyncService {

    private final LegalSyncStorage storage;
    private final ReportExporter reportExporter;
    private final AuditService auditService;
    private final AuthenticationService authenticationService;
    private final ClientService clientService;
    private final CaseService caseService;
    private final SearchEngine searchEngine;
    private final ReportService reportService;

    public LegalSyncService() {
        this(Path.of(""));
    }

    public LegalSyncService(Path baseDirectory) {
        JsonFileManager jsonStorage = new JsonFileManager(baseDirectory);
        CsvReportGenerator csvExporter = new CsvReportGenerator(jsonStorage.getReportsDirectory());
        this.storage = jsonStorage;
        this.reportExporter = csvExporter;
        try {
            this.storage.initializeStorage();
            this.auditService = new AuditService(this.storage);
            this.authenticationService = new AuthenticationService(this.storage, this.auditService);
            this.clientService = new ClientService(this.storage, this.authenticationService, this.auditService);
            this.caseService = new CaseService(this.storage, this.authenticationService, this.auditService);
            this.searchEngine = new SearchEngine();
            this.reportService = new ReportService(this.reportExporter, this.caseService,
                    this.authenticationService, this.auditService);
        } catch (PersistenceException e) {
            throw new IllegalStateException("Error crítico al inicializar el almacenamiento de LegalSync: " + e.getMessage(), e);
        }
    }

    public LegalSyncService(LegalSyncStorage storage, ReportExporter reportExporter) throws PersistenceException {
        this.storage = storage;
        this.reportExporter = reportExporter;
        this.storage.initializeStorage();
        this.auditService = new AuditService(this.storage);
        this.authenticationService = new AuthenticationService(this.storage, this.auditService);
        this.clientService = new ClientService(this.storage, this.authenticationService, this.auditService);
        this.caseService = new CaseService(this.storage, this.authenticationService, this.auditService);
        this.searchEngine = new SearchEngine();
        this.reportService = new ReportService(this.reportExporter, this.caseService,
                this.authenticationService, this.auditService);
    }

    // --- Modular Service Accessors ---

    public AuditService getAuditService() {
        return auditService;
    }

    public AuthenticationService getAuthenticationService() {
        return authenticationService;
    }

    public ClientService getClientService() {
        return clientService;
    }

    public CaseService getCaseService() {
        return caseService;
    }

    public SearchEngine getSearchEngine() {
        return searchEngine;
    }

    public ReportService getReportService() {
        return reportService;
    }

    // --- Facade Operations (FR-001 through FR-009) ---

    public void verifyWritePermission() throws LegalSyncException {
        authenticationService.requireWriteAccess();
    }

    public void verifyDirectorPermission() throws LegalSyncException {
        authenticationService.requireDirector();
    }

    public User authenticate(String email, String password) throws LegalSyncException {
        return authenticationService.login(email, password);
    }

    public long getRemainingLoginLockoutSeconds() {
        return authenticationService.getRemainingLockoutSeconds();
    }

    public void logout() throws PersistenceException {
        authenticationService.logout();
    }

    public void changeCurrentUserPassword(String oldPassword, String newPassword) throws LegalSyncException {
        authenticationService.changePassword(oldPassword, newPassword);
    }

    public User registerOrUpdateUserRole(String name, String email, String password, String role, boolean active)
            throws LegalSyncException {
        Role parsedRole = Role.fromString(role);
        return authenticationService.registerOrUpdateUser(name, email, password, parsedRole, active, "");
    }

    public Client registerClient(String idNumber, String name, String phone, String email, String address)
            throws LegalSyncException {
        return clientService.registerClient(idNumber, name, phone, email, address);
    }

    public Client updateClient(int clientId, String name, String phone, String email, String address)
            throws LegalSyncException {
        return clientService.updateClient(clientId, name, phone, email, address);
    }

    public boolean deleteClient(User actor, int clientId) throws LegalSyncException {
        return clientService.deleteClient(actor, clientId, caseService.getAllCases());
    }

    public boolean deleteClient(int clientId) throws LegalSyncException {
        return deleteClient(getCurrentUser(), clientId);
    }

    public Client findClientById(int clientId) {
        return clientService.findClientById(clientId);
    }

    public List<Client> searchClients(String query) {
        return clientService.searchClients(query);
    }

    public CaseFile registerCaseFile(int caseId, String docketNumber, String title, String processClass,
            String category, String priority, String judicialUnit, String status, String openingDate,
            Client client, Defendant defendant, Lawyer lawyer) throws LegalSyncException {
        LegalCategory parsedCategory = LegalCategory.fromString(category);
        Priority parsedPriority = Priority.fromString(priority);
        CaseStatus parsedStatus = CaseStatus.fromString(status);
        LocalDate parsedDate = ConsoleInputValidator.parseDateStrict(openingDate);
        return caseService.registerCaseFile(caseId, docketNumber, title, processClass,
                parsedCategory, parsedPriority, judicialUnit, parsedStatus, parsedDate,
                client, defendant, lawyer);
    }

    public CaseFile registerCaseFile(int caseId, String docketNumber, String title, String processClass,
            String category, String priority, String judicialUnit, String status, String openingDate,
            Client client, Defendant defendant, List<Lawyer> lawyers) throws LegalSyncException {
        LegalCategory parsedCategory = LegalCategory.fromString(category);
        Priority parsedPriority = Priority.fromString(priority);
        CaseStatus parsedStatus = CaseStatus.fromString(status);
        LocalDate parsedDate = ConsoleInputValidator.parseDateStrict(openingDate);
        return caseService.registerCaseFile(caseId, docketNumber, title, processClass,
                parsedCategory, parsedPriority, judicialUnit, parsedStatus, parsedDate,
                client, defendant, lawyers);
    }

    public CaseFile registerCaseFile(int caseId, CaseFileData data) throws LegalSyncException {
        return caseService.registerCaseFile(caseId, data);
    }

    public CaseFile updateCase(int caseId, CaseFileData data) throws LegalSyncException {
        return caseService.updateCase(caseId, data);
    }

    public boolean deleteCase(int caseId) throws LegalSyncException {
        return caseService.deleteCase(caseId);
    }

    public CaseFile updateCase(int caseId, String docketNumber, String title, String processClass,
            LegalCategory category, Priority priority, CaseStatus status, String judicialUnit,
            LocalDate openingDate, Client client, List<Lawyer> assignedLawyers,
            String defendantIdNumber, String defendantName,
            String defendantContactInfo, String defendantAddress) throws LegalSyncException {
        return caseService.updateCase(caseId, docketNumber, title, processClass, category, priority,
                status, judicialUnit, openingDate, client, assignedLawyers,
                defendantIdNumber, defendantName, defendantContactInfo, defendantAddress);
    }

    public void updateCaseStatus(int caseId, String newStatus, String newPriority) throws LegalSyncException {
        CaseStatus parsedStatus = (newStatus != null && !newStatus.trim().isEmpty())
                ? CaseStatus.fromString(newStatus)
                : null;
        Priority parsedPriority = (newPriority != null && !newPriority.trim().isEmpty())
                ? Priority.fromString(newPriority)
                : null;
        caseService.updateCaseStatus(caseId, parsedStatus, parsedPriority);
    }

    public CaseFile findCaseById(int caseId) {
        return searchEngine.searchByCaseId(caseService.getAllCases(), caseId);
    }

    public List<CaseFile> searchByClientName(String query) {
        return searchEngine.searchByClientName(caseService.getAllCases(), query);
    }

    public List<CaseFile> searchByLawyerName(String query) {
        return searchEngine.searchByLawyerName(caseService.getAllCases(), query);
    }

    public List<CaseFile> filterByCategory(String category) throws ValidationException {
        LegalCategory parsed = LegalCategory.fromString(category);
        return searchEngine.filterByCategory(caseService.getAllCases(), parsed);
    }

    public List<CaseFile> filterByStatus(String status) throws ValidationException {
        CaseStatus parsed = CaseStatus.fromString(status);
        return searchEngine.filterByStatus(caseService.getAllCases(), parsed);
    }

    public Expense addExpenseToCase(int caseId, String description, double amount, String date, boolean paid)
            throws LegalSyncException {
        return caseService.addExpense(caseId, description, amount,
                ConsoleInputValidator.parseDateStrict(date), paid);
    }

    public Expense markExpenseAsPaid(int caseId, int expenseId) throws LegalSyncException {
        return caseService.markExpenseAsPaid(caseId, expenseId);
    }

    public Expense updateExpense(int caseId, int expenseId, String description, double amount,
            LocalDate expenseDate, boolean paid) throws LegalSyncException {
        return caseService.updateExpense(caseId, expenseId, description, amount, expenseDate, paid);
    }

    public boolean deleteExpense(int caseId, int expenseId) throws LegalSyncException {
        return caseService.deleteExpense(caseId, expenseId);
    }

    public Deadline addDeadlineToCase(int caseId, String description, String disposition, String type,
            String targetDate, String assignedUser) throws LegalSyncException {
        String normalizedType = "JUDICIAL_TASK".equalsIgnoreCase(type) ? "TASK" : type;
        return caseService.addDeadline(caseId, description, disposition,
                DeadlineType.fromString(normalizedType),
                ConsoleInputValidator.parseDateStrict(targetDate), assignedUser);
    }

    public Deadline completeDeadlineTask(int caseId, int deadlineId) throws LegalSyncException {
        return caseService.completeDeadline(caseId, deadlineId);
    }

    public boolean deleteDeadline(int caseId, int deadlineId) throws LegalSyncException {
        return caseService.deleteDeadline(caseId, deadlineId);
    }

    public List<Deadline> getAllScheduleDeadlines() {
        return caseService.getChronologicalSchedule();
    }

    public Document attachDocumentToCase(int caseId, String name, String type, String filePath, String uploadDate)
            throws LegalSyncException {
        return caseService.attachDocument(caseId, name, type, filePath,
                ConsoleInputValidator.parseDateStrict(uploadDate));
    }

    public Evidence attachEvidenceToCase(int caseId, String description, String type, String filePath,
            String collectionDate) throws LegalSyncException {
        return caseService.attachEvidence(caseId, description, type, filePath,
                ConsoleInputValidator.parseDateStrict(collectionDate));
    }

    public boolean deleteDocument(int caseId, int documentId) throws LegalSyncException {
        return caseService.deleteDocument(caseId, documentId);
    }

    public boolean deleteEvidence(int caseId, int evidenceId) throws LegalSyncException {
        return caseService.deleteEvidence(caseId, evidenceId);
    }

    public boolean exportAllReportsToCsv() throws LegalSyncException {
        return !reportService.exportAllReports().isEmpty();
    }

    public List<AuditEntry> getAuditLog() throws LegalSyncException {
        return auditService.getAuditLog(authenticationService.getCurrentUser());
    }

    public List<User> getUsers() {
        return authenticationService.getAllUsers();
    }

    public List<User> getActiveUsers() {
        return authenticationService.getActiveUsers();
    }

    public List<Client> getClients() {
        return clientService.getAllClients();
    }

    public List<CaseFile> getCaseFiles() {
        return caseService.getAllCases();
    }

    public User getCurrentUser() {
        return authenticationService.getCurrentUser();
    }

    public void setCurrentUser(User currentUser) {
        authenticationService.setCurrentUser(currentUser);
    }
}
