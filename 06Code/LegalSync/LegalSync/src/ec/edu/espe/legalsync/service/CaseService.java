package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.EntityNotFoundException;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.exception.ValidationException;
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
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.utils.InputValidator;
import ec.edu.espe.legalsync.utils.LegalSyncStorage;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Core domain service managing legal case files (FR-004), itemized expenses
 * and client debt ledgers (FR-006), dispositions/tasks and chronological
 * schedule calendar (FR-007), and local document/evidence path links (FR-008).
 * Enforces RBAC and records every state-changing action in {@code audit_log.json}.
 *
 * @author CodeLex Team, ESPE
 */
public class CaseService {

    private final LegalSyncStorage storage;
    private final AuthenticationService authService;
    private final AuditService auditService;
    private final List<CaseFile> caseFiles;

    public CaseService(LegalSyncStorage storage, AuthenticationService authService, AuditService auditService)
            throws PersistenceException {
        this.storage = storage;
        this.authService = authService;
        this.auditService = auditService;
        this.caseFiles = new ArrayList<>(storage.loadCases());
        for (CaseFile caseFile : this.caseFiles) {
            if (caseFile != null) {
                caseFile.getAssignedLawyers();
            }
        }
    }

    // --- FR-004: Case Registration, Coding & Legal Classification ---

    public CaseFile registerCaseFile(int caseId, String docketNumber, String title, String processClass,
            LegalCategory category, Priority priority, String judicialUnit, CaseStatus status,
            LocalDate openingDate, Client client, Defendant defendant, Lawyer assignedLawyer)
            throws LegalSyncException {
        List<Lawyer> lawyers = (assignedLawyer != null)
                ? Collections.singletonList(assignedLawyer)
                : Collections.emptyList();
        return registerCaseFile(caseId, new CaseFileData(
                docketNumber, title, processClass, category, priority, status,
                judicialUnit, openingDate, client, lawyers, defendant));
    }

    public CaseFile registerCaseFile(int caseId, String docketNumber, String title, String processClass,
            LegalCategory category, Priority priority, String judicialUnit, CaseStatus status,
            LocalDate openingDate, Client client, Defendant defendant, List<Lawyer> assignedLawyers)
            throws LegalSyncException {
        return registerCaseFile(caseId, new CaseFileData(
                docketNumber, title, processClass, category, priority, status,
                judicialUnit, openingDate, client, assignedLawyers, defendant));
    }

    /**
     * Registers and persists a new validated judicial case using a concise
     * {@link CaseFileData} parameter object.
     *
     * @param caseId unique positive case identifier
     * @param data   validated case payload
     * @return newly created {@link CaseFile}
     * @throws LegalSyncException on RBAC, duplicate ID/docket, validation, or storage errors
     */
    public CaseFile registerCaseFile(int caseId, CaseFileData data) throws LegalSyncException {
        authService.requireWriteAccess();
        if (data == null) {
            throw new ValidationException("ERR-CASE-FIELDS", "Los datos del expediente son obligatorios.");
        }

        String safeDocket = InputValidator.validateSafeText(data.docketNumber(), "Código de juicio", 80, true);
        String safeTitle = InputValidator.validateSafeText(data.title(), "Título del caso", 180, true);
        String safeClass = InputValidator.validateSafeText(data.processClass(), "Clase de proceso", 120, true);
        String safeUnit = InputValidator.validateSafeText(data.judicialUnit(), "Unidad judicial", 180, true);

        if (findCaseById(caseId) != null) {
            throw new ValidationException("ERR-DUPLICATE-CASE-ID",
                    "Ya existe un expediente registrado con el ID " + caseId + ".");
        }
        if (findCaseByDocketNumber(safeDocket) != null) {
            throw new ValidationException("ERR-DUPLICATE-DOCKET",
                    "Ya existe un expediente con la codificación de juicio: " + safeDocket);
        }

        List<Lawyer> validLawyers = validateAssignedLawyers(data.assignedLawyers());
        CaseFile caseFile = new CaseFile(
                caseId, safeDocket, safeTitle, safeClass,
                data.category(), data.priority(), safeUnit, data.status(),
                data.openingDate(), data.client(), data.defendant(), validLawyers
        );
        caseFile.validate();

        caseFiles.add(caseFile);
        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "REGISTER_CASE [" + data.category().name() + " | " + data.status().name() + "]",
                caseFile.getDocketNumber());
        return caseFile;
    }

    public CaseFile updateCaseStatus(int caseId, CaseStatus newStatus, Priority newPriority)
            throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile caseFile = requireCaseById(caseId);

        if (newStatus != null) {
            caseFile.setStatus(newStatus);
        }
        if (newPriority != null) {
            caseFile.setPriority(newPriority);
        }
        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "UPDATE_CASE_STATUS -> " + caseFile.getStatus().name() + " / " + caseFile.getPriority().name(),
                caseFile.getDocketNumber());
        return caseFile;
    }

    /**
     * Performs a full validated update of an existing case file (docket number,
     * title, process class, legal category, priority, procedural status,
     * judicial unit, opening date, linked client, assigned lawyer, and
     * defendant profile), enforcing write RBAC, persisting, and logging in
     * {@code audit_log}.
     *
     * @param caseId existing case identifier
     * @param docketNumber updated official docket number
     * @param title updated case title
     * @param processClass updated process class
     * @param category updated legal category
     * @param priority updated case priority
     * @param status updated procedural status
     * @param judicialUnit updated judicial unit
     * @param openingDate updated opening date
     * @param client updated associated client
     * @param assignedLawyer updated assigned lawyer
     * @param defendantIdNumber updated defendant ID/RUC
     * @param defendantName updated defendant full name
     * @param defendantContactInfo updated defendant contact info
     * @param defendantAddress updated defendant address
     * @return the updated {@link CaseFile}
     * @throws LegalSyncException on RBAC, validation, lookup, or storage errors
     */
    public CaseFile updateCase(
            int caseId,
            String docketNumber,
            String title,
            String processClass,
            LegalCategory category,
            Priority priority,
            CaseStatus status,
            String judicialUnit,
            LocalDate openingDate,
            Client client,
            Lawyer assignedLawyer,
            String defendantIdNumber,
            String defendantName,
            String defendantContactInfo,
            String defendantAddress) throws LegalSyncException {
        List<Lawyer> lawyers = (assignedLawyer != null)
                ? Collections.singletonList(assignedLawyer)
                : Collections.emptyList();
        return updateCase(caseId, docketNumber, title, processClass, category, priority,
                status, judicialUnit, openingDate, client, lawyers,
                defendantIdNumber, defendantName, defendantContactInfo, defendantAddress);
    }

    /**
     * Performs a full validated update of an existing case file with one or more
     * assigned lawyers, enforcing write RBAC, persisting, and logging in
     * {@code audit_log}.
     *
     * @param caseId existing case identifier
     * @param docketNumber updated official docket number
     * @param title updated case title
     * @param processClass updated process class
     * @param category updated legal category
     * @param priority updated case priority
     * @param status updated procedural status
     * @param judicialUnit updated judicial unit
     * @param openingDate updated opening date
     * @param client updated associated client
     * @param assignedLawyers non-empty list of active assigned lawyers
     * @param defendantIdNumber updated defendant ID/RUC
     * @param defendantName updated defendant full name
     * @param defendantContactInfo updated defendant contact info
     * @param defendantAddress updated defendant address
     * @return the updated {@link CaseFile}
     * @throws LegalSyncException on RBAC, validation, lookup, or storage errors
     */
    public CaseFile updateCase(
            int caseId,
            String docketNumber,
            String title,
            String processClass,
            LegalCategory category,
            Priority priority,
            CaseStatus status,
            String judicialUnit,
            LocalDate openingDate,
            Client client,
            List<Lawyer> assignedLawyers,
            String defendantIdNumber,
            String defendantName,
            String defendantContactInfo,
            String defendantAddress) throws LegalSyncException {
        CaseFile existing = requireCaseById(caseId);
        Defendant currentDef = existing.getDefendant();
        int defId = (currentDef != null && currentDef.getDefendantId() > 0)
                ? currentDef.getDefendantId() : caseId;
        Defendant defendant = new Defendant(
                defId,
                InputValidator.validateEcuadorianIdNumber(defendantIdNumber),
                InputValidator.validateSafeText(defendantName, "Nombre del demandado", 120, true),
                InputValidator.validateSafeText(defendantContactInfo, "Teléfono / Contacto", 120, false),
                InputValidator.validateSafeText(defendantAddress, "Dirección del demandado",
                        InputValidator.MAX_ADDRESS_LENGTH, false)
        );
        return updateCase(caseId, new CaseFileData(
                docketNumber, title, processClass, category, priority, status,
                judicialUnit, openingDate, client, assignedLawyers, defendant));
    }

    /**
     * Performs a full validated update of an existing case file using a concise
     * {@link CaseFileData} parameter object.
     *
     * @param caseId existing case identifier
     * @param data   updated case payload
     * @return updated {@link CaseFile}
     * @throws LegalSyncException on RBAC, validation, lookup, or storage errors
     */
    public CaseFile updateCase(int caseId, CaseFileData data) throws LegalSyncException {
        authService.requireWriteAccess();
        if (data == null) {
            throw new ValidationException("ERR-CASE-FIELDS", "Los datos del expediente son obligatorios.");
        }
        CaseFile caseFile = requireCaseById(caseId);

        String safeDocket = InputValidator.validateSafeText(data.docketNumber(), "Código de juicio", 80, true);
        String safeTitle = InputValidator.validateSafeText(data.title(), "Título del caso", 180, true);
        String safeClass = InputValidator.validateSafeText(data.processClass(), "Clase de proceso", 120, true);
        String safeUnit = InputValidator.validateSafeText(data.judicialUnit(), "Unidad judicial", 180, true);

        CaseFile existingByDocket = findCaseByDocketNumber(safeDocket);
        if (existingByDocket != null && existingByDocket.getCaseId() != caseId) {
            throw new ValidationException("ERR-DUPLICATE-DOCKET",
                    "Ya existe otro expediente con la codificación de juicio: " + safeDocket);
        }
        if (data.category() == null) {
            throw new ValidationException("ERR-CASE-CATEGORY", "La categoría legal es obligatoria.");
        }
        if (data.priority() == null) {
            throw new ValidationException("ERR-CASE-PRIORITY", "La prioridad del caso es obligatoria.");
        }
        if (data.status() == null) {
            throw new ValidationException("ERR-CASE-STATUS", "El estado del caso es obligatorio.");
        }
        if (data.openingDate() == null) {
            throw new ValidationException("ERR-CASE-DATE", "La fecha de apertura del caso es obligatoria.");
        }
        if (data.client() == null) {
            throw new ValidationException("ERR-CASE-CLIENT", "El expediente debe tener un cliente asociado.");
        }
        List<Lawyer> validLawyers = validateAssignedLawyers(data.assignedLawyers());
        Defendant updatedDefendant = data.defendant();
        if (updatedDefendant == null) {
            throw new ValidationException("ERR-CASE-DEFENDANT", "El expediente debe tener un demandado asociado.");
        }
        updatedDefendant.validate();

        caseFile.setDocketNumber(safeDocket);
        caseFile.setTitle(safeTitle);
        caseFile.setProcessClass(safeClass);
        caseFile.setCategory(data.category());
        caseFile.setPriority(data.priority());
        caseFile.setStatus(data.status());
        caseFile.setJudicialUnit(safeUnit);
        caseFile.setOpeningDate(data.openingDate());
        caseFile.setClient(data.client());
        caseFile.setAssignedLawyers(validLawyers);
        caseFile.setDefendant(updatedDefendant);
        caseFile.validate();

        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "UPDATE_CASE [" + data.category().name() + " | " + data.status().name()
                + " | " + data.priority().name() + "]",
                caseFile.getDocketNumber());
        return caseFile;
    }

    /**
     * Deletes an existing case file from memory and persistent storage, enforcing
     * write RBAC and logging the action to {@code audit_log}.
     *
     * @param caseId identifier of the case to delete
     * @return {@code true} when deleted
     * @throws LegalSyncException on RBAC, lookup, or storage errors
     */
    public boolean deleteCase(int caseId) throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile target = requireCaseById(caseId);
        String docket = target.getDocketNumber();
        caseFiles.remove(target);
        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "DELETE_CASE (ID " + caseId + ")",
                docket);
        return true;
    }

    private static List<Lawyer> validateAssignedLawyers(List<Lawyer> assignedLawyers)
            throws ValidationException {
        if (assignedLawyers == null || assignedLawyers.isEmpty()) {
            throw new ValidationException("ERR-CASE-LAWYER",
                    "El expediente debe tener al menos un abogado asignado.");
        }
        List<Lawyer> normalized = new ArrayList<>();
        for (Object item : assignedLawyers) {
            if (!(item instanceof Lawyer lawyer) || lawyer.getRole() == null || !lawyer.getRole().isLawyerRole()) {
                throw new ValidationException("ERR-CASE-LAWYER",
                        "Todos los responsables asignados deben ser abogados válidos.");
            }
            if (!lawyer.isActive()) {
                String label = (lawyer.getName() != null && !lawyer.getName().trim().isEmpty())
                        ? lawyer.getName().trim() : lawyer.getEmail();
                throw new ValidationException("ERR-CASE-LAWYER-INACTIVE",
                        "El abogado asignado '" + label + "' debe estar activo.");
            }
            boolean duplicate = false;
            for (Lawyer existing : normalized) {
                boolean sameId = existing.getUserId() > 0 && lawyer.getUserId() > 0
                        && existing.getUserId() == lawyer.getUserId();
                boolean sameEmail = existing.getEmail() != null && lawyer.getEmail() != null
                        && !existing.getEmail().trim().isEmpty()
                        && existing.getEmail().trim().equalsIgnoreCase(lawyer.getEmail().trim());
                if (existing == lawyer || sameId || sameEmail) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                normalized.add(lawyer);
            }
        }
        if (normalized.isEmpty()) {
            throw new ValidationException("ERR-CASE-LAWYER",
                    "El expediente debe tener al menos un abogado asignado.");
        }
        return normalized;
    }

    public void updateCaseDefendant(int caseId, String name, String contactInfo, String address)
            throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile caseFile = requireCaseById(caseId);
        Defendant defendant = caseFile.getDefendant();
        if (defendant == null) {
            throw new EntityNotFoundException("ERR-DEFENDANT-NOT-FOUND",
                    "El caso #" + caseId + " no tiene un demandado registrado.");
        }
        String safeName = (name != null && !name.trim().isEmpty())
                ? InputValidator.validateSafeText(name, "Nombre demandado", 120, true) : null;
        String safeContact = (contactInfo != null && !contactInfo.trim().isEmpty())
                ? InputValidator.validateSafeText(contactInfo, "Contacto demandado", 120, false) : null;
        String safeAddress = (address != null && !address.trim().isEmpty())
                ? InputValidator.validateSafeText(address, "Dirección demandado", InputValidator.MAX_ADDRESS_LENGTH, false) : null;
        defendant.updateProfile(safeName, safeContact, safeAddress);
        defendant.validate();
        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "UPDATE_DEFENDANT -> " + defendant.getName(),
                caseFile.getDocketNumber());
    }

    // --- FR-006: Case Expense & Client Debt Ledger ---

    public Expense addExpense(int caseId, String description, double amount, LocalDate expenseDate, boolean paid)
            throws LegalSyncException {
        authService.requireWriteAccess();
        String safeDesc = InputValidator.validateSafeText(
                description, "Descripción del gasto", InputValidator.MAX_DESCRIPTION_LENGTH, true);
        InputValidator.validatePositiveAmount(amount, "Monto del gasto");
        CaseFile caseFile = requireCaseById(caseId);

        int nextExpenseId = generateNextExpenseId();
        Expense expense = new Expense(nextExpenseId, caseId, safeDesc, amount, expenseDate, paid);
        caseFile.addExpense(expense);

        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                String.format(Locale.US, "ADD_EXPENSE ($%.2f - %s)", amount, expense.getDescription()),
                caseFile.getDocketNumber());
        return expense;
    }

    public Expense markExpenseAsPaid(int caseId, int expenseId) throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile caseFile = requireCaseById(caseId);

        for (Expense expense : caseFile.getExpenses()) {
            if (expense.getExpenseId() == expenseId) {
                expense.markAsPaid();
                storage.saveCases(caseFiles);
                auditService.recordAction(authService.getCurrentUser(),
                        "PAY_EXPENSE (ID " + expenseId + ")",
                        caseFile.getDocketNumber());
                return expense;
            }
        }
        throw new EntityNotFoundException("ERR-EXPENSE-NOT-FOUND",
                "No se encontró el gasto ID " + expenseId + " en el caso #" + caseId + ".");
    }

    public Expense updateExpense(int caseId, int expenseId, String description, double amount,
            LocalDate expenseDate, boolean paid) throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile caseFile = requireCaseById(caseId);
        String safeDesc = InputValidator.validateSafeText(
                description, "Descripción del gasto", InputValidator.MAX_DESCRIPTION_LENGTH, true);
        InputValidator.validatePositiveAmount(amount, "Monto del gasto");

        for (Expense expense : caseFile.getExpenses()) {
            if (expense.getExpenseId() == expenseId) {
                expense.setDescription(safeDesc);
                expense.setAmount(amount);
                expense.setExpenseDate(expenseDate != null ? expenseDate : LocalDate.now());
                expense.setPaid(paid);
                storage.saveCases(caseFiles);
                auditService.recordAction(authService.getCurrentUser(),
                        String.format(Locale.US, "UPDATE_EXPENSE (ID %d - $%.2f)", expenseId, amount),
                        caseFile.getDocketNumber());
                return expense;
            }
        }
        throw new EntityNotFoundException("ERR-EXPENSE-NOT-FOUND",
                "No se encontró el gasto ID " + expenseId + " en el caso #" + caseId + ".");
    }

    public boolean deleteExpense(int caseId, int expenseId) throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile caseFile = requireCaseById(caseId);
        if (!caseFile.removeExpense(expenseId)) {
            throw new EntityNotFoundException("ERR-EXPENSE-NOT-FOUND",
                    "No se encontró el gasto ID " + expenseId + " en el caso #" + caseId + ".");
        }
        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "DELETE_EXPENSE (ID " + expenseId + ")",
                caseFile.getDocketNumber());
        return true;
    }

    public String getCaseDebtStatusLabel(int caseId) throws EntityNotFoundException {
        CaseFile caseFile = requireCaseById(caseId);
        return caseFile.isPaidInFull() ? "PAGADO EN SU TOTALIDAD" : "PENDIENTE";
    }

    // --- FR-007: Dispositions, Pending Tasks & Chronological Schedule Calendar ---

    public Deadline addDeadline(int caseId, String description, String disposition, DeadlineType type,
            LocalDate targetDate, String assignedUser) throws LegalSyncException {
        authService.requirePermission(
                Permissible.PERMISSION_ISSUE_DISPOSITIONS,
                "Acceso denegado: solo los abogados pueden registrar nuevas disposiciones procesales."
        );
        String safeDescription = InputValidator.validateSafeText(
                description, "Descripción de diligencia", InputValidator.MAX_DESCRIPTION_LENGTH, true);
        String safeDisposition = InputValidator.validateSafeText(
                disposition, "Disposición del abogado", InputValidator.MAX_DESCRIPTION_LENGTH, false);
        String safeAssigned = InputValidator.validateSafeText(
                assignedUser, "Responsable asignado", InputValidator.MAX_EMAIL_LENGTH, true);
        CaseFile caseFile = requireCaseById(caseId);

        int nextDeadlineId = generateNextDeadlineId();
        Deadline deadline = new Deadline(nextDeadlineId, caseId, safeDescription, safeDisposition,
                type, targetDate, safeAssigned, false);
        deadline.validate();
        caseFile.addDeadline(deadline);

        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "ADD_DISPOSITION_TASK [" + type.name() + " | " + targetDate + "]",
                caseFile.getDocketNumber());
        return deadline;
    }

    public Deadline updateDeadline(int caseId, int deadlineId, String newDescription,
            String newDisposition, LocalDate newTargetDate, String newAssignedUser) throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile caseFile = requireCaseById(caseId);

        for (Deadline deadline : caseFile.getDeadlines()) {
            if (deadline.getDeadlineId() == deadlineId) {
                if (newDescription != null && !newDescription.trim().isEmpty()) {
                    deadline.setDescription(InputValidator.validateSafeText(
                            newDescription, "Descripción", InputValidator.MAX_DESCRIPTION_LENGTH, true));
                }
                if (newDisposition != null && !newDisposition.trim().isEmpty()) {
                    deadline.setDisposition(InputValidator.validateSafeText(
                            newDisposition, "Disposición", InputValidator.MAX_DESCRIPTION_LENGTH, false));
                }
                if (newTargetDate != null) {
                    deadline.setTargetDate(newTargetDate);
                }
                if (newAssignedUser != null && !newAssignedUser.trim().isEmpty()) {
                    deadline.setAssignedUser(InputValidator.validateSafeText(
                            newAssignedUser, "Responsable", InputValidator.MAX_EMAIL_LENGTH, true));
                }
                deadline.validate();
                storage.saveCases(caseFiles);
                auditService.recordAction(authService.getCurrentUser(),
                        "UPDATE_TASK (ID " + deadlineId + ")",
                        caseFile.getDocketNumber());
                return deadline;
            }
        }
        throw new EntityNotFoundException("ERR-TASK-NOT-FOUND",
                "No se encontró la tarea ID " + deadlineId + " en el caso #" + caseId + ".");
    }

    public Deadline completeDeadline(int caseId, int deadlineId) throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile caseFile = requireCaseById(caseId);

        for (Deadline deadline : caseFile.getDeadlines()) {
            if (deadline.getDeadlineId() == deadlineId) {
                deadline.markCompleted();
                storage.saveCases(caseFiles);
                auditService.recordAction(authService.getCurrentUser(),
                        "COMPLETE_TASK (ID " + deadlineId + ")",
                        caseFile.getDocketNumber());
                return deadline;
            }
        }
        throw new EntityNotFoundException("ERR-TASK-NOT-FOUND",
                "No se encontró la tarea ID " + deadlineId + " en el caso #" + caseId + ".");
    }

    public boolean deleteDeadline(int caseId, int deadlineId) throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile caseFile = requireCaseById(caseId);
        if (!caseFile.removeDeadline(deadlineId)) {
            throw new EntityNotFoundException("ERR-TASK-NOT-FOUND",
                    "No se encontró la tarea ID " + deadlineId + " en el caso #" + caseId + ".");
        }
        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "DELETE_TASK (ID " + deadlineId + ")",
                caseFile.getDocketNumber());
        return true;
    }

    /**
     * Returns all hearings and procedural tasks across all case files sorted
     * chronologically by targetDate (ascending). Accessible to all active roles
     * including SECRETARY (FR-007.3).
     *
     * @return chronologically ordered unmodifiable list of deadlines
     */
    public List<Deadline> getChronologicalSchedule() {
        List<Deadline> allDeadlines = new ArrayList<>();
        for (CaseFile caseFile : caseFiles) {
            allDeadlines.addAll(caseFile.getDeadlines());
        }
        Collections.sort(allDeadlines);
        return Collections.unmodifiableList(allDeadlines);
    }

    // --- FR-008: Document & Evidence Local File Path Registration ---

    public Document attachDocument(int caseId, String name, String type, String filePath, LocalDate uploadDate)
            throws LegalSyncException {
        authService.requireWriteAccess();
        String safeName = InputValidator.validateSafeText(name, "Nombre del documento", 160, true);
        String safeType = InputValidator.validateSafeText(type, "Formato / Tipo", 60, true);
        String safePath = InputValidator.validateFilePath(filePath);
        CaseFile caseFile = requireCaseById(caseId);

        int nextDocId = generateNextDocumentId();
        Document document = new Document(nextDocId, caseId, safeName, safeType, safePath, uploadDate);
        document.validate();
        caseFile.addDocument(document);

        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "ATTACH_DOCUMENT (" + document.getName() + ")",
                caseFile.getDocketNumber());
        return document;
    }

    public Evidence attachEvidence(int caseId, String description, String type, String filePath,
            LocalDate collectionDate) throws LegalSyncException {
        authService.requireWriteAccess();
        String safeDescription = InputValidator.validateSafeText(
                description, "Descripción de evidencia", InputValidator.MAX_DESCRIPTION_LENGTH, true);
        String safeType = InputValidator.validateSafeText(type, "Tipo de evidencia", 60, true);
        String safePath = InputValidator.validateFilePath(filePath);
        CaseFile caseFile = requireCaseById(caseId);

        int nextEvidenceId = generateNextEvidenceId();
        Evidence evidence = new Evidence(nextEvidenceId, caseId, safeDescription, safeType, safePath, collectionDate);
        evidence.validate();
        caseFile.addEvidence(evidence);

        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "ATTACH_EVIDENCE (" + evidence.getType() + ")",
                caseFile.getDocketNumber());
        return evidence;
    }

    public boolean deleteDocument(int caseId, int documentId) throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile caseFile = requireCaseById(caseId);
        if (!caseFile.removeDocument(documentId)) {
            throw new EntityNotFoundException("ERR-DOCUMENT-NOT-FOUND",
                    "No se encontró el documento ID " + documentId + " en el caso #" + caseId + ".");
        }
        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "DELETE_DOCUMENT (ID " + documentId + ")",
                caseFile.getDocketNumber());
        return true;
    }

    public boolean deleteEvidence(int caseId, int evidenceId) throws LegalSyncException {
        authService.requireWriteAccess();
        CaseFile caseFile = requireCaseById(caseId);
        if (!caseFile.removeEvidence(evidenceId)) {
            throw new EntityNotFoundException("ERR-EVIDENCE-NOT-FOUND",
                    "No se encontró la evidencia ID " + evidenceId + " en el caso #" + caseId + ".");
        }
        storage.saveCases(caseFiles);
        auditService.recordAction(authService.getCurrentUser(),
                "DELETE_EVIDENCE (ID " + evidenceId + ")",
                caseFile.getDocketNumber());
        return true;
    }

    // --- Query Helpers ---

    public CaseFile findCaseById(int caseId) {
        for (CaseFile caseFile : caseFiles) {
            if (caseFile.getCaseId() == caseId) {
                return caseFile;
            }
        }
        return null;
    }

    public CaseFile findCaseByDocketNumber(String docketNumber) {
        if (docketNumber == null || docketNumber.trim().isEmpty()) {
            return null;
        }
        String normalized = docketNumber.trim();
        for (CaseFile caseFile : caseFiles) {
            if (caseFile.getDocketNumber().equalsIgnoreCase(normalized)) {
                return caseFile;
            }
        }
        return null;
    }

    public CaseFile requireCaseById(int caseId) throws EntityNotFoundException {
        CaseFile caseFile = findCaseById(caseId);
        if (caseFile == null) {
            throw new EntityNotFoundException("ERR-CASE-NOT-FOUND",
                    "No se encontró ningún expediente con el ID " + caseId + ".");
        }
        return caseFile;
    }

    public List<CaseFile> getAllCases() {
        return Collections.unmodifiableList(caseFiles);
    }

    public int generateNextCaseId() {
        int maxId = 100;
        for (CaseFile caseFile : caseFiles) {
            if (caseFile.getCaseId() > maxId) {
                maxId = caseFile.getCaseId();
            }
        }
        return maxId + 1;
    }

    private int generateNextExpenseId() {
        int maxId = 0;
        for (CaseFile cf : caseFiles) {
            for (Expense expense : cf.getExpenses()) {
                if (expense.getExpenseId() > maxId) {
                    maxId = expense.getExpenseId();
                }
            }
        }
        return maxId + 1;
    }

    private int generateNextDeadlineId() {
        int maxId = 0;
        for (CaseFile cf : caseFiles) {
            for (Deadline deadline : cf.getDeadlines()) {
                if (deadline.getDeadlineId() > maxId) {
                    maxId = deadline.getDeadlineId();
                }
            }
        }
        return maxId + 1;
    }

    private int generateNextDocumentId() {
        int maxId = 0;
        for (CaseFile cf : caseFiles) {
            for (Document doc : cf.getDocuments()) {
                if (doc.getDocumentId() > maxId) {
                    maxId = doc.getDocumentId();
                }
            }
        }
        return maxId + 1;
    }

    private int generateNextEvidenceId() {
        int maxId = 0;
        for (CaseFile cf : caseFiles) {
            for (Evidence ev : cf.getEvidences()) {
                if (ev.getEvidenceId() > maxId) {
                    maxId = ev.getEvidenceId();
                }
            }
        }
        return maxId + 1;
    }
}
