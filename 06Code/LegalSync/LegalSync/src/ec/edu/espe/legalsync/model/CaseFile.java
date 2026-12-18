package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

/**
 * Core aggregate entity representing a judicial case file (SRS FR-004, Sec. 6).
 * Implements UML Composition (documents, evidences, deadlines, expenses),
 * Aggregation (client, defendant), and Association (assignedLawyers / primary
 * assignedLawyer).
 *
 * @author CodeLex Team, ESPE
 */
public class CaseFile {

    private static final double DEBT_EPSILON = 0.005;

    private int caseId;
    private String docketNumber;
    private String title;
    private String processClass;
    private LegalCategory category;
    private Priority priority;
    private String judicialUnit;
    private CaseStatus status;
    private LocalDate openingDate;

    // Aggregation relationships
    private Client client;
    private Defendant defendant;

    // Association relationships (primary assignedLawyer kept synchronized for backward compatibility)
    private Lawyer assignedLawyer;
    private List<Lawyer> assignedLawyers = new ArrayList<>();

    // Composition relationships
    private List<Document> documents;
    private List<Evidence> evidences;
    private List<Deadline> deadlines;
    private List<Expense> expenses;

    public CaseFile() {
        this.assignedLawyers = new ArrayList<>();
        this.documents = new ArrayList<>();
        this.evidences = new ArrayList<>();
        this.deadlines = new ArrayList<>();
        this.expenses = new ArrayList<>();
        this.category = LegalCategory.CIVIL;
        this.priority = Priority.MEDIUM;
        this.status = CaseStatus.ACTIVE;
    }

    public CaseFile(int caseId, String docketNumber, String title, String processClass,
            LegalCategory category, Priority priority, String judicialUnit, CaseStatus status,
            LocalDate openingDate, Client client, Defendant defendant, Lawyer assignedLawyer) {
        this();
        this.caseId = caseId;
        this.docketNumber = (docketNumber != null) ? docketNumber.trim() : "";
        this.title = (title != null) ? title.trim() : "";
        this.processClass = (processClass != null) ? processClass.trim() : "";
        this.category = category;
        this.priority = priority;
        this.judicialUnit = (judicialUnit != null) ? judicialUnit.trim() : "";
        this.status = status;
        this.openingDate = openingDate;
        this.client = client;
        this.defendant = defendant;
        setAssignedLawyer(assignedLawyer);
    }

    public CaseFile(int caseId, String docketNumber, String title, String processClass,
            LegalCategory category, Priority priority, String judicialUnit, CaseStatus status,
            LocalDate openingDate, Client client, Defendant defendant, List<Lawyer> assignedLawyers) {
        this();
        this.caseId = caseId;
        this.docketNumber = (docketNumber != null) ? docketNumber.trim() : "";
        this.title = (title != null) ? title.trim() : "";
        this.processClass = (processClass != null) ? processClass.trim() : "";
        this.category = category;
        this.priority = priority;
        this.judicialUnit = (judicialUnit != null) ? judicialUnit.trim() : "";
        this.status = status;
        this.openingDate = openingDate;
        this.client = client;
        this.defendant = defendant;
        setAssignedLawyers(assignedLawyers);
    }

    /**
     * Validates all mandatory classification and relationship fields required by
     * FR-004.1 and BR-003.
     *
     * @return true if all mandatory fields are present and valid
     */
    public boolean validateMandatoryFields() {
        syncAssignedLawyers();
        return caseId > 0
                && isNotBlank(docketNumber)
                && isNotBlank(title)
                && isNotBlank(processClass)
                && category != null
                && priority != null
                && isNotBlank(judicialUnit)
                && status != null
                && openingDate != null
                && client != null
                && defendant != null
                && !assignedLawyers.isEmpty();
    }

    /**
     * Strictly validates mandatory fields and throws a descriptive Spanish
     * ValidationException when a requirement is violated.
     *
     * @throws ValidationException if any mandatory field is missing or invalid
     */
    public void validate() throws ValidationException {
        if (caseId <= 0) {
            throw new ValidationException("ERR-CASE-ID", "El ID del caso debe ser un número entero mayor que cero.");
        }
        if (!isNotBlank(docketNumber)) {
            throw new ValidationException("ERR-CASE-DOCKET", "La codificación oficial del juicio es obligatoria.");
        }
        if (!isNotBlank(title)) {
            throw new ValidationException("ERR-CASE-TITLE", "El título del expediente es obligatorio.");
        }
        if (!isNotBlank(processClass)) {
            throw new ValidationException("ERR-CASE-PROCESS", "La clase de proceso es obligatoria.");
        }
        if (category == null) {
            throw new ValidationException("ERR-CASE-CATEGORY", "La categoría legal es obligatoria.");
        }
        if (priority == null) {
            throw new ValidationException("ERR-CASE-PRIORITY", "La prioridad del caso es obligatoria.");
        }
        if (!isNotBlank(judicialUnit)) {
            throw new ValidationException("ERR-CASE-UNIT", "La unidad judicial es obligatoria.");
        }
        if (status == null) {
            throw new ValidationException("ERR-CASE-STATUS", "El estado del caso es obligatorio.");
        }
        if (openingDate == null) {
            throw new ValidationException("ERR-CASE-DATE", "La fecha de apertura del caso es obligatoria (AAAA-MM-DD).");
        }
        if (client == null) {
            throw new ValidationException("ERR-CASE-CLIENT", "El expediente debe tener un cliente asociado.");
        }
        if (defendant == null) {
            throw new ValidationException("ERR-CASE-DEFENDANT", "El expediente debe tener un demandado asociado.");
        }
        syncAssignedLawyers();
        if (assignedLawyers.isEmpty()) {
            throw new ValidationException("ERR-CASE-LAWYER", "El expediente debe tener al menos un abogado asignado.");
        }
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public void addDocument(Document document) {
        if (document != null) {
            ensureListsInitialized();
            if (this.caseId > 0 && document.getCaseId() <= 0) {
                document.setCaseId(this.caseId);
            }
            this.documents.add(document);
        }
    }

    public void addEvidence(Evidence evidence) {
        if (evidence != null) {
            ensureListsInitialized();
            if (this.caseId > 0 && evidence.getCaseId() <= 0) {
                evidence.setCaseId(this.caseId);
            }
            this.evidences.add(evidence);
        }
    }

    public void addDeadline(Deadline deadline) {
        if (deadline != null) {
            ensureListsInitialized();
            this.deadlines.add(deadline);
        }
    }

    public void addExpense(Expense expense) {
        if (expense != null) {
            ensureListsInitialized();
            this.expenses.add(expense);
        }
    }

    public boolean removeExpense(int expenseId) {
        ensureListsInitialized();
        return this.expenses.removeIf(e -> e.getExpenseId() == expenseId);
    }

    public boolean removeDeadline(int deadlineId) {
        ensureListsInitialized();
        return this.deadlines.removeIf(d -> d.getDeadlineId() == deadlineId);
    }

    public boolean removeDocument(int documentId) {
        ensureListsInitialized();
        return this.documents.removeIf(d -> d.getDocumentId() == documentId);
    }

    public boolean removeEvidence(int evidenceId) {
        ensureListsInitialized();
        return this.evidences.removeIf(e -> e.getEvidenceId() == evidenceId);
    }

    public double calculateTotalBilled() {
        ensureListsInitialized();
        double total = 0.0;
        for (Expense expense : expenses) {
            total += expense.getAmount();
        }
        return roundTwoDecimals(total);
    }

    public double calculateTotalPaid() {
        ensureListsInitialized();
        double paidTotal = 0.0;
        for (Expense expense : expenses) {
            if (expense.isPaid()) {
                paidTotal += expense.getAmount();
            }
        }
        return roundTwoDecimals(paidTotal);
    }

    /**
     * Computes remaining unpaid client debt per BR-004 (sum of expenses where paid == false).
     *
     * @return pending debt amount in USD
     */
    public double calculateTotalDebt() {
        ensureListsInitialized();
        double debt = 0.0;
        for (Expense expense : expenses) {
            if (!expense.isPaid()) {
                debt += expense.getAmount();
            }
        }
        return roundTwoDecimals(debt);
    }

    /**
     * Evaluates BR-004: account balance is PAID IN FULL only when unpaid expenses equal $0.00.
     *
     * @return true if no pending debt remains
     */
    public boolean isPaidInFull() {
        return calculateTotalDebt() < DEBT_EPSILON;
    }

    private static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private void ensureListsInitialized() {
        syncAssignedLawyers();
        if (this.documents == null) {
            this.documents = new ArrayList<>();
        }
        if (this.evidences == null) {
            this.evidences = new ArrayList<>();
        }
        if (this.deadlines == null) {
            this.deadlines = new ArrayList<>();
        }
        if (this.expenses == null) {
            this.expenses = new ArrayList<>();
        }
    }

    private static boolean isSameLawyer(Lawyer first, Lawyer second) {
        if (first == second) {
            return true;
        }
        if (first == null || second == null) {
            return false;
        }
        if (first.getUserId() > 0 && second.getUserId() > 0 && first.getUserId() == second.getUserId()) {
            return true;
        }
        String firstEmail = first.getEmail();
        String secondEmail = second.getEmail();
        return isNotBlank(firstEmail) && isNotBlank(secondEmail)
                && firstEmail.trim().equalsIgnoreCase(secondEmail.trim());
    }

    private void syncAssignedLawyers() {
        if (this.assignedLawyers == null) {
            this.assignedLawyers = new ArrayList<>();
        }
        List<Lawyer> normalized = new ArrayList<>();
        for (Lawyer candidate : this.assignedLawyers) {
            if (candidate == null) {
                continue;
            }
            boolean duplicate = false;
            for (Lawyer existing : normalized) {
                if (isSameLawyer(existing, candidate)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                normalized.add(candidate);
            }
        }
        if (normalized.isEmpty() && this.assignedLawyer != null) {
            normalized.add(this.assignedLawyer);
        }
        this.assignedLawyers = normalized;
        this.assignedLawyer = normalized.isEmpty() ? null : normalized.get(0);
    }

    public String getSummary() {
        String clientName = (client != null) ? client.getName() : "N/A";
        String lawyerName = getAssignedLawyersDisplay();
        String categoryText = (category != null) ? category.getDisplayName() : "N/A";
        String priorityText = (priority != null) ? priority.getDisplayName() : "N/A";
        String statusText = (status != null) ? status.getDisplayName() : "N/A";
        String paymentState = isPaidInFull()
                ? "COMPLETO ($0.00)"
                : String.format(Locale.US, "PENDIENTE ($%.2f)", calculateTotalDebt());
        return String.format(
                "ID Caso: %d | Juicio: %-16s | Categoría: %-19s | Prioridad: %-5s | Estado: %-11s | Cliente: %-20s | Abogado: %-18s | Deuda: %s",
                caseId, docketNumber, categoryText, priorityText, statusText, clientName, lawyerName, paymentState);
    }

    public int getCaseId() {
        return caseId;
    }

    public void setCaseId(int caseId) {
        this.caseId = caseId;
    }

    public String getDocketNumber() {
        return docketNumber;
    }

    public void setDocketNumber(String docketNumber) {
        if (docketNumber != null) {
            this.docketNumber = docketNumber.trim();
        }
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        if (title != null) {
            this.title = title.trim();
        }
    }

    public String getProcessClass() {
        return processClass;
    }

    public void setProcessClass(String processClass) {
        if (processClass != null) {
            this.processClass = processClass.trim();
        }
    }

    public LegalCategory getCategory() {
        return category;
    }

    public void setCategory(LegalCategory category) {
        if (category != null) {
            this.category = category;
        }
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        if (priority != null) {
            this.priority = priority;
        }
    }

    public String getJudicialUnit() {
        return judicialUnit;
    }

    public void setJudicialUnit(String judicialUnit) {
        if (judicialUnit != null) {
            this.judicialUnit = judicialUnit.trim();
        }
    }

    public CaseStatus getStatus() {
        return status;
    }

    public void setStatus(CaseStatus status) {
        if (status != null) {
            this.status = status;
        }
    }

    public LocalDate getOpeningDate() {
        return openingDate;
    }

    public void setOpeningDate(LocalDate openingDate) {
        this.openingDate = openingDate;
    }

    public Client getClient() {
        return client;
    }

    public void setClient(Client client) {
        this.client = client;
    }

    public Defendant getDefendant() {
        return defendant;
    }

    public void setDefendant(Defendant defendant) {
        this.defendant = defendant;
    }

    public Lawyer getAssignedLawyer() {
        syncAssignedLawyers();
        return assignedLawyer;
    }

    public void setAssignedLawyer(Lawyer assignedLawyer) {
        setAssignedLawyers(assignedLawyer != null
                ? Collections.singletonList(assignedLawyer)
                : Collections.emptyList());
    }

    public List<Lawyer> getAssignedLawyers() {
        syncAssignedLawyers();
        return Collections.unmodifiableList(new ArrayList<>(assignedLawyers));
    }

    public void setAssignedLawyers(List<Lawyer> lawyers) {
        List<Lawyer> normalized = new ArrayList<>();
        if (lawyers != null) {
            for (Lawyer candidate : lawyers) {
                if (candidate == null) {
                    continue;
                }
                boolean duplicate = false;
                for (Lawyer existing : normalized) {
                    if (isSameLawyer(existing, candidate)) {
                        duplicate = true;
                        break;
                    }
                }
                if (!duplicate) {
                    normalized.add(candidate);
                }
            }
        }
        this.assignedLawyers = normalized;
        this.assignedLawyer = normalized.isEmpty() ? null : normalized.get(0);
    }

    public boolean addAssignedLawyer(Lawyer lawyer) {
        syncAssignedLawyers();
        if (lawyer == null) {
            return false;
        }
        for (Lawyer existing : this.assignedLawyers) {
            if (isSameLawyer(existing, lawyer)) {
                return false;
            }
        }
        this.assignedLawyers.add(lawyer);
        this.assignedLawyer = this.assignedLawyers.get(0);
        return true;
    }

    public boolean removeAssignedLawyer(Lawyer lawyer) {
        syncAssignedLawyers();
        if (lawyer == null) {
            return false;
        }
        boolean removed = this.assignedLawyers.removeIf(existing -> isSameLawyer(existing, lawyer));
        this.assignedLawyer = this.assignedLawyers.isEmpty() ? null : this.assignedLawyers.get(0);
        return removed;
    }

    public String getAssignedLawyersDisplay() {
        syncAssignedLawyers();
        if (assignedLawyers.isEmpty()) {
            return "N/A";
        }
        StringJoiner joiner = new StringJoiner(", ");
        for (Lawyer lawyer : assignedLawyers) {
            String name = lawyer.getName();
            if (isNotBlank(name)) {
                joiner.add(name.trim());
            } else if (isNotBlank(lawyer.getEmail())) {
                joiner.add(lawyer.getEmail().trim());
            }
        }
        String result = joiner.toString();
        return result.isEmpty() ? "N/A" : result;
    }

    public List<Document> getDocuments() {
        ensureListsInitialized();
        return documents;
    }

    public void setDocuments(List<Document> documents) {
        this.documents = (documents != null) ? new ArrayList<>(documents) : new ArrayList<>();
    }

    public List<Evidence> getEvidences() {
        ensureListsInitialized();
        return evidences;
    }

    public void setEvidences(List<Evidence> evidences) {
        this.evidences = (evidences != null) ? new ArrayList<>(evidences) : new ArrayList<>();
    }

    public List<Deadline> getDeadlines() {
        ensureListsInitialized();
        return deadlines;
    }

    public void setDeadlines(List<Deadline> deadlines) {
        this.deadlines = (deadlines != null) ? new ArrayList<>(deadlines) : new ArrayList<>();
    }

    public List<Expense> getExpenses() {
        ensureListsInitialized();
        return expenses;
    }

    public void setExpenses(List<Expense> expenses) {
        this.expenses = (expenses != null) ? new ArrayList<>(expenses) : new ArrayList<>();
    }

    @Override
    public String toString() {
        return getSummary();
    }
}
