package ec.edu.espe.legalsync.model;

import ec.edu.espe.legalsync.exception.ValidationException;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Composed entity representing an itemized procedural or legal expense inside a
 * CaseFile (SRS FR-006, BR-004, Sec. 6).
 *
 * @author CodeLex Team, ESPE
 */
public class Expense {

    private int expenseId;
    private int caseId;
    private String description;
    private double amount;
    private LocalDate expenseDate;
    private boolean paid;

    public Expense() {
        this.paid = false;
    }

    public Expense(int expenseId, int caseId, String description, double amount,
            LocalDate expenseDate, boolean paid) throws ValidationException {
        this.expenseId = expenseId;
        this.caseId = caseId;
        this.description = (description != null) ? description.trim() : "";
        validateAmountValue(amount);
        this.amount = amount;
        this.expenseDate = expenseDate;
        this.paid = paid;
        validateState();
    }

    public void validate() throws ValidationException {
        validateState();
    }

    private void validateState() throws ValidationException {
        if (expenseId <= 0) {
            throw new ValidationException("ERR-EXPENSE-ID", "El identificador del gasto debe ser mayor que cero.");
        }
        if (caseId <= 0) {
            throw new ValidationException("ERR-EXPENSE-CASE", "El gasto debe estar vinculado a un ID de caso válido.");
        }
        if (description == null || description.trim().isEmpty()) {
            throw new ValidationException("ERR-EXPENSE-DESC", "La descripción del gasto legal es obligatoria.");
        }
        validateAmountValue(amount);
        if (expenseDate == null) {
            throw new ValidationException("ERR-EXPENSE-DATE", "La fecha del gasto es obligatoria (AAAA-MM-DD).");
        }
    }

    private static void validateAmountValue(double amount) throws ValidationException {
        if (amount <= 0.0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
            throw new ValidationException("ERR-EXPENSE-AMOUNT", "El monto del gasto debe ser mayor a $0.00.");
        }
    }

    public void markAsPaid() {
        this.paid = true;
    }

    public String getDetails() {
        String dateText = (expenseDate != null) ? expenseDate.toString() : "N/A";
        String paymentLabel = paid ? "PAGADO" : "PENDIENTE";
        return String.format(Locale.US,
                "ID Gasto: %d | Caso: %d | Fecha: %-10s | Monto: $%-8.2f | Estado: %-9s | Descripción: %s",
                expenseId, caseId, dateText, amount, paymentLabel, description);
    }

    public int getExpenseId() {
        return expenseId;
    }

    public void setExpenseId(int expenseId) {
        this.expenseId = expenseId;
    }

    public int getCaseId() {
        return caseId;
    }

    public void setCaseId(int caseId) {
        this.caseId = caseId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        if (description != null) {
            this.description = description.trim();
        }
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) throws ValidationException {
        validateAmountValue(amount);
        this.amount = amount;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public void setExpenseDate(LocalDate expenseDate) {
        this.expenseDate = expenseDate;
    }

    public boolean isPaid() {
        return paid;
    }

    public void setPaid(boolean paid) {
        this.paid = paid;
    }

    @Override
    public String toString() {
        return getDetails();
    }
}
