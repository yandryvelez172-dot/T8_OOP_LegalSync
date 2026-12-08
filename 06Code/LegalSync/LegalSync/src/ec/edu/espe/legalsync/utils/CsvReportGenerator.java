package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Generates and reads RFC 4180 compliant UTF-8 CSV reports for LegalSync
 * (SRS FR-009.3, NFR-003, INT-002).
 *
 * @author CodeLex Team, ESPE
 */
public class CsvReportGenerator implements ReportExporter {

    public static final String REPORTS_DIRECTORY = "reports";
    public static final String CASES_REPORT_FILE = "cases_report.csv";
    public static final String BILLING_REPORT_FILE = "billing_report.csv";
    private static final char UTF8_BOM = '\uFEFF';

    private static final String CASES_HEADER =
            "ID Caso,Código de Juicio,Título,Clase de Proceso,Categoría Legal,Prioridad,Unidad Judicial,Estado,Fecha de Apertura,Cliente,Demandado,Abogados Asignados";

    private static final String BILLING_HEADER =
            "ID Caso,Código de Juicio,Cliente,Cédula/RUC Cliente,ID Gasto,Fecha Gasto,Descripción del Gasto,Monto (USD),Estado del Gasto,Total Facturado (USD),Total Pagado (USD),Deuda Pendiente (USD),Estado de Cuenta";

    private static final String CASE_BILLING_HEADER =
            "Fecha,Descripción del Gasto,Monto (USD),Estado";

    private static final String ACCOUNT_PAID_IN_FULL = "PAGADO EN SU TOTALIDAD";
    private static final String ACCOUNT_PENDING = "PENDIENTE";

    private final Path reportsDirectory;

    public CsvReportGenerator() {
        this(Path.of(REPORTS_DIRECTORY));
    }

    public CsvReportGenerator(Path reportsDirectory) {
        this.reportsDirectory = (reportsDirectory != null) ? reportsDirectory : Path.of(REPORTS_DIRECTORY);
    }

    @Override
    public Path exportCasesReport(List<CaseFile> cases) throws PersistenceException {
        ensureReportsDirectory();
        Path outputPath = reportsDirectory.resolve(CASES_REPORT_FILE);
        List<CaseFile> safeCases = (cases != null) ? cases : Collections.emptyList();

        try (BufferedWriter writer = Files.newBufferedWriter(outputPath, StandardCharsets.UTF_8)) {
            writer.write(UTF8_BOM);
            writer.write(CASES_HEADER);
            writer.newLine();

            for (CaseFile caseFile : safeCases) {
                if (caseFile == null) {
                    continue;
                }
                String categoryLabel = (caseFile.getCategory() != null) ? caseFile.getCategory().getDisplayName() : "N/A";
                String priorityLabel = (caseFile.getPriority() != null) ? caseFile.getPriority().getDisplayName() : "N/A";
                String statusLabel = (caseFile.getStatus() != null) ? caseFile.getStatus().getDisplayName() : "N/A";
                String openingDate = (caseFile.getOpeningDate() != null) ? caseFile.getOpeningDate().toString() : "";
                String clientName = (caseFile.getClient() != null) ? caseFile.getClient().getName() : "N/A";
                String defendantName = (caseFile.getDefendant() != null) ? caseFile.getDefendant().getName() : "N/A";
                String lawyerNames = caseFile.getAssignedLawyersDisplay();

                writer.write(joinCsvRow(
                        String.valueOf(caseFile.getCaseId()),
                        caseFile.getDocketNumber(),
                        caseFile.getTitle(),
                        caseFile.getProcessClass(),
                        categoryLabel,
                        priorityLabel,
                        caseFile.getJudicialUnit(),
                        statusLabel,
                        openingDate,
                        clientName,
                        defendantName,
                        lawyerNames
                ));
                writer.newLine();
            }
            return outputPath;
        } catch (IOException e) {
            throw new PersistenceException("ERR-CSV-CASES",
                    "No se pudo generar el reporte de casos en CSV: " + outputPath, e);
        }
    }

    @Override
    public Path exportBillingReport(List<CaseFile> cases) throws PersistenceException {
        ensureReportsDirectory();
        Path outputPath = reportsDirectory.resolve(BILLING_REPORT_FILE);
        List<CaseFile> safeCases = (cases != null) ? cases : Collections.emptyList();

        try (BufferedWriter writer = Files.newBufferedWriter(outputPath, StandardCharsets.UTF_8)) {
            writer.write(UTF8_BOM);
            writer.write(BILLING_HEADER);
            writer.newLine();

            for (CaseFile caseFile : safeCases) {
                if (caseFile == null) {
                    continue;
                }
                String clientName = (caseFile.getClient() != null) ? caseFile.getClient().getName() : "N/A";
                String clientIdNumber = (caseFile.getClient() != null) ? caseFile.getClient().getIdNumber() : "N/A";
                String totalBilled = formatAmount(caseFile.calculateTotalBilled());
                String totalPaid = formatAmount(caseFile.calculateTotalPaid());
                String pendingDebt = formatAmount(caseFile.calculateTotalDebt());
                String accountStatus = caseFile.isPaidInFull() ? ACCOUNT_PAID_IN_FULL : ACCOUNT_PENDING;

                List<Expense> expenses = caseFile.getExpenses();
                if (expenses.isEmpty()) {
                    writer.write(joinCsvRow(
                            String.valueOf(caseFile.getCaseId()),
                            caseFile.getDocketNumber(),
                            clientName,
                            clientIdNumber,
                            "0",
                            "N/A",
                            "Sin gastos registrados",
                            formatAmount(0.0),
                            "N/A",
                            totalBilled,
                            totalPaid,
                            pendingDebt,
                            accountStatus
                    ));
                    writer.newLine();
                } else {
                    for (Expense expense : expenses) {
                        String expenseDate = (expense.getExpenseDate() != null) ? expense.getExpenseDate().toString() : "N/A";
                        String expenseStatus = expense.isPaid() ? "PAGADO" : "PENDIENTE";
                        writer.write(joinCsvRow(
                                String.valueOf(caseFile.getCaseId()),
                                caseFile.getDocketNumber(),
                                clientName,
                                clientIdNumber,
                                String.valueOf(expense.getExpenseId()),
                                expenseDate,
                                expense.getDescription(),
                                formatAmount(expense.getAmount()),
                                expenseStatus,
                                totalBilled,
                                totalPaid,
                                pendingDebt,
                                accountStatus
                        ));
                        writer.newLine();
                    }
                }
            }
            return outputPath;
        } catch (IOException e) {
            throw new PersistenceException("ERR-CSV-BILLING",
                    "No se pudo generar el reporte de facturación en CSV: " + outputPath, e);
        }
    }

    /**
     * Exports an individual billing and account statement CSV for a single
     * {@link CaseFile} to {@code outputPath} using UTF-8 with BOM
     * ({@code EF BB BF}) and RFC 4180 + CSV formula-injection sanitization.
     *
     * @param caseFile target case file
     * @param outputPath destination {@code .csv} file path
     * @return path to the written CSV file
     * @throws PersistenceException if arguments are invalid or writing fails
     */
    public Path exportCaseBillingCsv(CaseFile caseFile, Path outputPath) throws PersistenceException {
        if (caseFile == null) {
            throw new PersistenceException("ERR-CSV-CASE-BILLING",
                    "El expediente es obligatorio para exportar la facturación en CSV.");
        }
        if (outputPath == null) {
            throw new PersistenceException("ERR-CSV-CASE-BILLING",
                    "La ruta de destino del archivo CSV es obligatoria.");
        }
        try {
            Path parent = outputPath.toAbsolutePath().getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            try (BufferedWriter writer = Files.newBufferedWriter(outputPath, StandardCharsets.UTF_8)) {
                writer.write(UTF8_BOM);
                writer.write(CASE_BILLING_HEADER);
                writer.newLine();

                List<Expense> expenses = caseFile.getExpenses();
                if (expenses.isEmpty()) {
                    writer.write(joinCsvRow(
                            "N/A",
                            "Sin gastos registrados",
                            formatAmount(0.0),
                            ACCOUNT_PAID_IN_FULL
                    ));
                    writer.newLine();
                } else {
                    for (Expense expense : expenses) {
                        if (expense == null) {
                            continue;
                        }
                        String expenseDate = (expense.getExpenseDate() != null)
                                ? expense.getExpenseDate().toString() : "N/A";
                        String expenseStatus = expense.isPaid() ? "PAGADO" : "PENDIENTE";
                        writer.write(joinCsvRow(
                                expenseDate,
                                expense.getDescription(),
                                formatAmount(expense.getAmount()),
                                expenseStatus
                        ));
                        writer.newLine();
                    }
                }

                String docket = (caseFile.getDocketNumber() != null && !caseFile.getDocketNumber().trim().isEmpty())
                        ? caseFile.getDocketNumber().trim() : "N/A";
                String clientName = (caseFile.getClient() != null && caseFile.getClient().getName() != null)
                        ? caseFile.getClient().getName() : "N/A";
                String accountStatus = caseFile.isPaidInFull() ? ACCOUNT_PAID_IN_FULL : ACCOUNT_PENDING;

                writer.newLine();
                writer.write(joinCsvRow("Expediente", docket, "Cliente", clientName));
                writer.newLine();
                writer.write(joinCsvRow("Total Facturado (USD)", "", formatAmount(caseFile.calculateTotalBilled()), ""));
                writer.newLine();
                writer.write(joinCsvRow("Total Pagado (USD)", "", formatAmount(caseFile.calculateTotalPaid()), ""));
                writer.newLine();
                writer.write(joinCsvRow("Deuda Pendiente (USD)", "", formatAmount(caseFile.calculateTotalDebt()), ""));
                writer.newLine();
                writer.write(joinCsvRow("Estado de Cuenta", "", "", accountStatus));
                writer.newLine();
            }
            return outputPath;
        } catch (IOException e) {
            throw new PersistenceException("ERR-CSV-CASE-BILLING",
                    "No se pudo generar la facturación del expediente en CSV: " + outputPath, e);
        }
    }

    @Override
    public List<String[]> readCsvReport(Path csvPath) throws PersistenceException {
        if (csvPath == null || !Files.exists(csvPath)) {
            throw new PersistenceException("ERR-CSV-NOT-FOUND",
                    "No se encontró el archivo CSV especificado para lectura.");
        }
        try {
            String content = stripUtf8Bom(Files.readString(csvPath, StandardCharsets.UTF_8));
            return parseRfc4180Csv(content);
        } catch (IOException e) {
            throw new PersistenceException("ERR-CSV-READ",
                    "No se pudo leer el archivo CSV: " + csvPath.getFileName(), e);
        }
    }

    @Override
    public List<CaseFile> importCasesFromCsv(Path csvPath) throws PersistenceException {
        List<String[]> rows = readCsvReport(csvPath);
        List<CaseFile> importedCases = new ArrayList<>();
        if (rows.size() <= 1) {
            return importedCases;
        }

        for (int i = 1; i < rows.size(); i++) {
            String[] cols = rows.get(i);
            if (cols.length < 12) {
                throw new PersistenceException("ERR-CSV-FORMAT",
                        "Formato de fila inválido en CSV de casos (línea " + (i + 1) + "): se esperaban 12 columnas.");
            }
            try {
                int caseId = Integer.parseInt(cols[0].trim());
                String docketNumber = cols[1].trim();
                String title = cols[2].trim();
                String processClass = cols[3].trim();
                LegalCategory category = parseCategory(cols[4].trim());
                Priority priority = parsePriority(cols[5].trim());
                String judicialUnit = cols[6].trim();
                CaseStatus status = parseStatus(cols[7].trim());
                LocalDate openingDate = LocalDate.parse(cols[8].trim());

                Client client = new Client(caseId, "N/A", cols[9].trim(), "", "", "");
                Defendant defendant = new Defendant(caseId, "N/A", cols[10].trim(), "", "");
                List<Lawyer> lawyers = parseLawyersFromCsvCell(cols[11].trim());

                importedCases.add(new CaseFile(
                        caseId, docketNumber, title, processClass,
                        category, priority, judicialUnit, status,
                        openingDate, client, defendant, lawyers
                ));
            } catch (NumberFormatException | DateTimeParseException e) {
                throw new PersistenceException("ERR-CSV-DATA",
                        "Error al convertir los datos de la línea " + (i + 1) + " del archivo CSV.", e);
            }
        }
        return importedCases;
    }

    public static String escapeCsvField(String value) {
        if (value == null) {
            return "";
        }
        String sanitized = InputValidator.sanitizeCsvCell(value);
        boolean needsQuotes = sanitized.contains(",")
                || sanitized.contains("\"")
                || sanitized.contains("\n")
                || sanitized.contains("\r");
        if (needsQuotes) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }

    private static String joinCsvRow(String... fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escapeCsvField(fields[i]));
        }
        return sb.toString();
    }

    private static String formatAmount(double amount) {
        return String.format(Locale.US, "%.2f", amount);
    }

    private static String stripUtf8Bom(String content) {
        if (content != null && !content.isEmpty() && content.charAt(0) == UTF8_BOM) {
            return content.substring(1);
        }
        return content;
    }

    private static List<String[]> parseRfc4180Csv(String content) {
        List<String[]> rows = new ArrayList<>();
        String normalized = stripUtf8Bom(content);
        if (normalized == null || normalized.isEmpty()) {
            return rows;
        }

        List<String> currentRow = new ArrayList<>();
        StringBuilder currentField = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (inQuotes) {
                if (ch == '\"') {
                    if (i + 1 < normalized.length() && normalized.charAt(i + 1) == '\"') {
                        currentField.append('\"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    currentField.append(ch);
                }
            } else {
                if (ch == '\"') {
                    inQuotes = true;
                } else if (ch == ',') {
                    currentRow.add(currentField.toString());
                    currentField.setLength(0);
                } else if (ch == '\r') {
                    if (i + 1 < normalized.length() && normalized.charAt(i + 1) == '\n') {
                        i++;
                    }
                    currentRow.add(currentField.toString());
                    currentField.setLength(0);
                    if (!isBlankRow(currentRow)) {
                        rows.add(currentRow.toArray(new String[0]));
                    }
                    currentRow = new ArrayList<>();
                } else if (ch == '\n') {
                    currentRow.add(currentField.toString());
                    currentField.setLength(0);
                    if (!isBlankRow(currentRow)) {
                        rows.add(currentRow.toArray(new String[0]));
                    }
                    currentRow = new ArrayList<>();
                } else {
                    currentField.append(ch);
                }
            }
        }

        if (currentField.length() > 0 || !currentRow.isEmpty()) {
            currentRow.add(currentField.toString());
            if (!isBlankRow(currentRow)) {
                rows.add(currentRow.toArray(new String[0]));
            }
        }
        return rows;
    }

    private static boolean isBlankRow(List<String> row) {
        return row.size() == 1 && row.get(0).trim().isEmpty();
    }

    private static LegalCategory parseCategory(String value) {
        for (LegalCategory category : LegalCategory.values()) {
            if (category.name().equalsIgnoreCase(value) || category.getDisplayName().equalsIgnoreCase(value)) {
                return category;
            }
        }
        return LegalCategory.CIVIL;
    }

    private static Priority parsePriority(String value) {
        for (Priority priority : Priority.values()) {
            if (priority.name().equalsIgnoreCase(value) || priority.getDisplayName().equalsIgnoreCase(value)) {
                return priority;
            }
        }
        return Priority.MEDIUM;
    }

    private static CaseStatus parseStatus(String value) {
        for (CaseStatus status : CaseStatus.values()) {
            if (status.name().equalsIgnoreCase(value) || status.getDisplayName().equalsIgnoreCase(value)) {
                return status;
            }
        }
        return CaseStatus.ACTIVE;
    }

    private static List<Lawyer> parseLawyersFromCsvCell(String rawCell) {
        List<Lawyer> lawyers = new ArrayList<>();
        if (rawCell == null || rawCell.trim().isEmpty() || "N/A".equalsIgnoreCase(rawCell.trim())) {
            String fallback = (rawCell != null) ? rawCell.trim() : "";
            lawyers.add(new Lawyer(1, fallback, "", "Abogado Asociado", ""));
            return lawyers;
        }
        String[] parts = rawCell.split(",");
        int idx = 1;
        for (String part : parts) {
            String name = part.trim();
            if (!name.isEmpty()) {
                lawyers.add(new Lawyer(idx++, name, "", "Abogado Asociado", ""));
            }
        }
        if (lawyers.isEmpty()) {
            lawyers.add(new Lawyer(1, rawCell.trim(), "", "Abogado Asociado", ""));
        }
        return lawyers;
    }

    private void ensureReportsDirectory() throws PersistenceException {
        try {
            if (!Files.exists(reportsDirectory)) {
                Files.createDirectories(reportsDirectory);
            }
        } catch (IOException e) {
            throw new PersistenceException("ERR-CSV-DIR",
                    "No se pudo crear el directorio de reportes: " + reportsDirectory, e);
        }
    }

    public Path getReportsDirectory() {
        return reportsDirectory;
    }
}
