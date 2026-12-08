package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.utils.CsvReportGenerator;
import ec.edu.espe.legalsync.utils.PdfReportExporter;
import ec.edu.espe.legalsync.utils.ReportExporter;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Service coordinating CSV report generation and reading (SRS FR-009.3).
 * Allowed for all active roles including DIRECTOR and SECRETARY (BR-002).
 *
 * @author CodeLex Team, ESPE
 */
public class ReportService {

    private final ReportExporter reportExporter;
    private final CaseService caseService;
    private final AuthenticationService authService;
    private final AuditService auditService;

    public ReportService(ReportExporter reportExporter, CaseService caseService,
            AuthenticationService authService, AuditService auditService) {
        this.reportExporter = reportExporter;
        this.caseService = caseService;
        this.authService = authService;
        this.auditService = auditService;
    }

    public Path exportCasesReport() throws LegalSyncException {
        authService.requirePermission(
                Permissible.PERMISSION_EXPORT_REPORTS,
                "Acceso denegado: su cuenta no tiene permiso para exportar reportes CSV."
        );
        Path generated = reportExporter.exportCasesReport(caseService.getAllCases());
        auditService.recordAction(authService.getCurrentUser(), "EXPORT_CASES_REPORT_CSV", "ALL");
        return generated;
    }

    public Path exportBillingReport() throws LegalSyncException {
        authService.requirePermission(
                Permissible.PERMISSION_EXPORT_REPORTS,
                "Acceso denegado: su cuenta no tiene permiso para exportar reportes CSV."
        );
        Path generated = reportExporter.exportBillingReport(caseService.getAllCases());
        auditService.recordAction(authService.getCurrentUser(), "EXPORT_BILLING_REPORT_CSV", "ALL");
        return generated;
    }

    public List<Path> exportAllReports() throws LegalSyncException {
        authService.requirePermission(
                Permissible.PERMISSION_EXPORT_REPORTS,
                "Acceso denegado: su cuenta no tiene permiso para exportar reportes CSV."
        );
        List<CaseFile> cases = caseService.getAllCases();
        Path casesPath = reportExporter.exportCasesReport(cases);
        Path billingPath = reportExporter.exportBillingReport(cases);
        auditService.recordAction(authService.getCurrentUser(),
                "EXPORT_CSV_REPORTS (cases_report.csv & billing_report.csv)", "ALL");
        return List.of(casesPath, billingPath);
    }

    public List<String[]> readCsvReport(Path csvPath) throws LegalSyncException {
        authService.requireAuthenticated();
        return reportExporter.readCsvReport(csvPath);
    }

    public List<CaseFile> importCasesFromCsv(Path csvPath) throws LegalSyncException {
        authService.requireWriteAccess();
        return reportExporter.importCasesFromCsv(csvPath);
    }

    /**
     * Generates a formatted PDF 1.4 report from tabular report data, enforcing
     * {@code PERMISSION_EXPORT_REPORTS} and recording the export in
     * {@code audit_log}.
     *
     * @param outputPath target {@code .pdf} file path
     * @param reportTitle descriptive title of the report
     * @param headers column header names
     * @param rows tabular data rows
     * @param summaryLines optional executive summary lines
     * @return path to the created PDF file
     * @throws LegalSyncException on permission or I/O failure
     */
    public Path exportReportToPdf(Path outputPath, String reportTitle,
            String[] headers, List<String[]> rows, List<String> summaryLines)
            throws LegalSyncException {
        authService.requirePermission(
                Permissible.PERMISSION_EXPORT_REPORTS,
                "Acceso denegado: su cuenta no tiene permiso para exportar reportes PDF."
        );
        User current = authService.getCurrentUser();
        String actorLabel = (current != null)
                ? current.getName() + " (" + current.getEmail() + ")"
                : "Usuario del Sistema";
        Path generated = PdfReportExporter.exportTableToPdf(
                outputPath, reportTitle, actorLabel, headers, rows, summaryLines);
        auditService.recordAction(current, "EXPORT_PDF_REPORT (" + reportTitle + ")", "ALL");
        return generated;
    }

    /**
     * Generates an official individual PDF 1.4 dossier for a single case file
     * (general docket metadata, client, defendant, assigned lawyer, hearings /
     * deadlines table, and financial summary), enforcing export permission and
     * logging the action in {@code audit_log}.
     *
     * @param caseId target case identifier
     * @param outputPath destination {@code .pdf} path
     * @return path to the created PDF file
     * @throws LegalSyncException on permission, lookup, or I/O error
     */
    public Path exportCaseDossierPdf(int caseId, Path outputPath) throws LegalSyncException {
        CaseFile caseFile = caseService.requireCaseById(caseId);
        return exportCaseDossierPdf(caseFile, outputPath);
    }

    /**
     * Generates an official individual PDF 1.4 dossier for the supplied
     * {@link CaseFile}.
     *
     * @param caseFile target case file
     * @param outputPath destination {@code .pdf} path
     * @return path to the created PDF file
     * @throws LegalSyncException on permission, validation, or I/O error
     */
    public Path exportCaseDossierPdf(CaseFile caseFile, Path outputPath) throws LegalSyncException {
        authService.requirePermission(
                Permissible.PERMISSION_EXPORT_REPORTS,
                "Acceso denegado: su cuenta no tiene permiso para exportar fichas de expediente en PDF."
        );
        if (caseFile == null) {
            throw new ValidationException("ERR-CASE-REQUIRED",
                    "Seleccione un expediente válido para generar su ficha PDF.");
        }

        User current = authService.getCurrentUser();
        String actorLabel = buildActorLabel(current);
        String docket = safeText(caseFile.getDocketNumber(), "N/A");

        List<String[]> generalEntries = new ArrayList<>();
        generalEntries.add(new String[]{"Código de Juicio:", docket});
        generalEntries.add(new String[]{"Fecha de Apertura:",
            caseFile.getOpeningDate() != null ? caseFile.getOpeningDate().toString() : "N/A"});
        generalEntries.add(new String[]{"Título del Caso:", safeText(caseFile.getTitle(), "N/A")});
        generalEntries.add(new String[]{"Clase de Proceso:", safeText(caseFile.getProcessClass(), "N/A")});
        generalEntries.add(new String[]{"Categoría Legal:",
            caseFile.getCategory() != null ? caseFile.getCategory().getDisplayName() : "N/A"});
        generalEntries.add(new String[]{"Prioridad:",
            caseFile.getPriority() != null ? caseFile.getPriority().getDisplayName() : "N/A"});
        generalEntries.add(new String[]{"Estado Procesal:",
            caseFile.getStatus() != null ? caseFile.getStatus().getDisplayName() : "N/A"});
        generalEntries.add(new String[]{"Unidad Judicial:", safeText(caseFile.getJudicialUnit(), "N/A")});

        List<String[]> partiesEntries = new ArrayList<>();
        Client client = caseFile.getClient();
        partiesEntries.add(new String[]{"Cliente:",
            client != null ? safeText(client.getName(), "N/A") : "N/A"});
        partiesEntries.add(new String[]{"Cédula/RUC Cliente:",
            client != null ? safeText(client.getIdNumber(), "N/A") : "N/A"});
        partiesEntries.add(new String[]{"Contacto Cliente:",
            client != null ? safeText(client.getPhone(), "N/A") + " | " + safeText(client.getEmail(), "N/A") : "N/A"});
        partiesEntries.add(new String[]{"Dirección Cliente:",
            client != null ? safeText(client.getAddress(), "N/A") : "N/A"});

        Defendant defendant = caseFile.getDefendant();
        partiesEntries.add(new String[]{"Demandado:",
            defendant != null ? safeText(defendant.getName(), "N/A") : "N/A"});
        partiesEntries.add(new String[]{"Cédula Demandado:",
            defendant != null ? safeText(defendant.getIdNumber(), "N/A") : "N/A"});
        partiesEntries.add(new String[]{"Contacto Demand.:",
            defendant != null ? safeText(defendant.getContactInfo(), "N/A") : "N/A"});
        partiesEntries.add(new String[]{"Dirección Demand.:",
            defendant != null ? safeText(defendant.getAddress(), "N/A") : "N/A"});

        List<Lawyer> assignedLawyers = caseFile.getAssignedLawyers();
        partiesEntries.add(new String[]{"Abogados Asignados:", caseFile.getAssignedLawyersDisplay()});
        partiesEntries.add(new String[]{"Correos / Matrículas:", formatLawyersContactSummary(assignedLawyers)});

        List<PdfReportExporter.KeyValueSection> infoSections = List.of(
                new PdfReportExporter.KeyValueSection("Datos Generales del Expediente", generalEntries),
                new PdfReportExporter.KeyValueSection("Partes Procesales y Abogados Responsables", partiesEntries)
        );

        String[] deadlineHeaders = {"Fecha Objetivo", "Tipo", "Audiencia / Diligencia", "Disposición", "Responsable", "Estado"};
        List<String[]> deadlineRows = new ArrayList<>();
        for (Deadline dl : caseFile.getDeadlines()) {
            String stateText;
            if (dl.isCompleted()) {
                stateText = "COMPLETADA";
            } else if (dl.calculateRemainingDays() < 0) {
                stateText = "VENCIDA";
            } else {
                stateText = "PENDIENTE";
            }
            deadlineRows.add(new String[]{
                dl.getTargetDate() != null ? dl.getTargetDate().toString() : "N/A",
                dl.getType() != null ? dl.getType().getDisplayName() : "N/A",
                safeText(dl.getDescription(), ""),
                safeText(dl.getDisposition(), ""),
                safeText(dl.getAssignedUser(), "N/A"),
                stateText
            });
        }
        if (deadlineRows.isEmpty()) {
            deadlineRows.add(new String[]{"—", "—", "No existen audiencias ni plazos registrados en este expediente.", "—", "—", "—"});
        }

        List<PdfReportExporter.TableSection> tableSections = List.of(
                new PdfReportExporter.TableSection(
                        "Audiencias y Plazos del Expediente (" + caseFile.getDeadlines().size() + ")",
                        deadlineHeaders,
                        deadlineRows
                )
        );

        String accountState = caseFile.isPaidInFull() ? "PAGADO EN SU TOTALIDAD" : "PENDIENTE";
        List<String> summaryLines = List.of(
                String.format(Locale.US,
                        "Total Facturado: $%.2f   |   Total Pagado: $%.2f   |   Deuda Pendiente: $%.2f",
                        caseFile.calculateTotalBilled(),
                        caseFile.calculateTotalPaid(),
                        caseFile.calculateTotalDebt()),
                "Estado de Cuenta: " + accountState
                        + "   |   Gastos registrados: " + caseFile.getExpenses().size()
                        + "   |   Documentos: " + caseFile.getDocuments().size()
                        + "   |   Evidencias: " + caseFile.getEvidences().size()
        );

        Path generated = PdfReportExporter.exportStructuredPdf(
                outputPath,
                "Ficha Integral del Expediente — Juicio " + docket,
                actorLabel,
                "Expediente: " + docket,
                infoSections,
                tableSections,
                "Resumen Financiero y Documental",
                summaryLines
        );
        auditService.recordAction(current, "EXPORT_CASE_DOSSIER_PDF (" + docket + ")", docket);
        return generated;
    }

    /**
     * Generates an official PDF 1.4 billing and account statement for a single
     * case file by ID, enforcing export permission and recording in
     * {@code audit_log}.
     *
     * @param caseId target case identifier
     * @param outputPath destination {@code .pdf} path
     * @return path to the created PDF file
     * @throws LegalSyncException on permission, lookup, or I/O error
     */
    public Path exportCaseBillingPdf(int caseId, Path outputPath) throws LegalSyncException {
        CaseFile caseFile = caseService.requireCaseById(caseId);
        return exportCaseBillingPdf(caseFile, outputPath);
    }

    /**
     * Generates an official PDF 1.4 billing and account statement for the
     * supplied {@link CaseFile}.
     *
     * @param caseFile target case file
     * @param outputPath destination {@code .pdf} path
     * @return path to the created PDF file
     * @throws LegalSyncException on permission, validation, or I/O error
     */
    public Path exportCaseBillingPdf(CaseFile caseFile, Path outputPath) throws LegalSyncException {
        authService.requirePermission(
                Permissible.PERMISSION_EXPORT_REPORTS,
                "Acceso denegado: su cuenta no tiene permiso para exportar estados de cuenta en PDF."
        );
        if (caseFile == null) {
            throw new ValidationException("ERR-CASE-REQUIRED",
                    "Seleccione un expediente válido para generar su estado de cuenta PDF.");
        }

        User current = authService.getCurrentUser();
        String actorLabel = buildActorLabel(current);
        String docket = safeText(caseFile.getDocketNumber(), "N/A");
        Client client = caseFile.getClient();

        List<String[]> headerEntries = new ArrayList<>();
        headerEntries.add(new String[]{"Código de Juicio:", docket});
        headerEntries.add(new String[]{"Estado Procesal:",
            caseFile.getStatus() != null ? caseFile.getStatus().getDisplayName() : "N/A"});
        headerEntries.add(new String[]{"Título del Caso:", safeText(caseFile.getTitle(), "N/A")});
        headerEntries.add(new String[]{"Categoría Legal:",
            caseFile.getCategory() != null ? caseFile.getCategory().getDisplayName() : "N/A"});
        headerEntries.add(new String[]{"Cliente:",
            client != null ? safeText(client.getName(), "N/A") : "N/A"});
        headerEntries.add(new String[]{"Cédula / RUC:",
            client != null ? safeText(client.getIdNumber(), "N/A") : "N/A"});
        headerEntries.add(new String[]{"Contacto Cliente:",
            client != null ? safeText(client.getPhone(), "N/A") + " | " + safeText(client.getEmail(), "N/A") : "N/A"});
        headerEntries.add(new String[]{"Abogados Asignados:", caseFile.getAssignedLawyersDisplay()});

        List<PdfReportExporter.KeyValueSection> infoSections = List.of(
                new PdfReportExporter.KeyValueSection("Encabezado del Expediente y Cliente", headerEntries)
        );

        String[] expenseHeaders = {"Fecha", "Descripción", "Monto", "Estado"};
        List<String[]> expenseRows = new ArrayList<>();
        for (Expense ex : caseFile.getExpenses()) {
            expenseRows.add(new String[]{
                ex.getExpenseDate() != null ? ex.getExpenseDate().toString() : "N/A",
                safeText(ex.getDescription(), ""),
                String.format(Locale.US, "$%.2f", ex.getAmount()),
                ex.isPaid() ? "PAGADO" : "PENDIENTE"
            });
        }
        if (expenseRows.isEmpty()) {
            expenseRows.add(new String[]{"—", "No existen gastos registrados en este expediente.", "$0.00", "PAGADO EN SU TOTALIDAD"});
        }

        List<PdfReportExporter.TableSection> tableSections = List.of(
                new PdfReportExporter.TableSection(
                        "Detalle de Gastos Facturados (" + caseFile.getExpenses().size() + ")",
                        expenseHeaders,
                        expenseRows
                )
        );

        String accountState = caseFile.isPaidInFull() ? "PAGADO EN SU TOTALIDAD" : "PENDIENTE";
        List<String> summaryLines = List.of(
                String.format(Locale.US, "Total Facturado: $%.2f   |   Total Pagado: $%.2f",
                        caseFile.calculateTotalBilled(), caseFile.calculateTotalPaid()),
                String.format(Locale.US, "Deuda Pendiente: $%.2f   |   Estado de Cuenta: %s",
                        caseFile.calculateTotalDebt(), accountState)
        );

        Path generated = PdfReportExporter.exportStructuredPdf(
                outputPath,
                "Facturación y Estado de Cuenta — Juicio " + docket,
                actorLabel,
                "Gastos registrados: " + caseFile.getExpenses().size(),
                infoSections,
                tableSections,
                "Cuadro de Totales y Estado de Cuenta",
                summaryLines
        );
        auditService.recordAction(current, "EXPORT_CASE_BILLING_PDF (" + docket + ")", docket);
        return generated;
    }

    /**
     * Generates an individual billing CSV file for a single case file by ID,
     * delegating strictly to {@link CsvReportGenerator} (UTF-8 BOM + CSV
     * formula-injection sanitization). Propagates any write error and records
     * the audit entry only after the file has been written successfully.
     *
     * @param caseId target case identifier
     * @param outputPath destination {@code .csv} path
     * @return path to the written CSV file
     * @throws LegalSyncException on permission, lookup, validation, or I/O error
     */
    public Path exportCaseBillingCsv(int caseId, Path outputPath) throws LegalSyncException {
        CaseFile caseFile = caseService.requireCaseById(caseId);
        return exportCaseBillingCsv(caseFile, outputPath);
    }

    /**
     * Generates an individual billing CSV file for the supplied
     * {@link CaseFile} strictly through {@link CsvReportGenerator}. Records an
     * audit entry only if writing succeeds.
     *
     * @param caseFile target case file
     * @param outputPath destination {@code .csv} path
     * @return path to the written CSV file
     * @throws LegalSyncException on permission, validation, or I/O error
     */
    public Path exportCaseBillingCsv(CaseFile caseFile, Path outputPath) throws LegalSyncException {
        authService.requirePermission(
                Permissible.PERMISSION_EXPORT_REPORTS,
                "Acceso denegado: su cuenta no tiene permiso para exportar facturación en CSV."
        );
        if (caseFile == null) {
            throw new ValidationException("ERR-CASE-REQUIRED",
                    "Seleccione un expediente válido para exportar su facturación en CSV.");
        }
        if (outputPath == null) {
            throw new ValidationException("ERR-CSV-PATH",
                    "La ruta de destino del archivo CSV es obligatoria.");
        }

        CsvReportGenerator csvGenerator = (reportExporter instanceof CsvReportGenerator existing)
                ? existing
                : new CsvReportGenerator(outputPath.toAbsolutePath().getParent());

        // Strict order: write file first; propagate exceptions before auditing
        Path generated = csvGenerator.exportCaseBillingCsv(caseFile, outputPath);
        String docket = safeText(caseFile.getDocketNumber(), "N/A");
        auditService.recordAction(authService.getCurrentUser(),
                "EXPORT_CASE_BILLING_CSV (" + docket + ")", docket);
        return generated;
    }

    private static String buildActorLabel(User user) {
        return (user != null)
                ? user.getName() + " (" + user.getEmail() + ")"
                : "Usuario del Sistema";
    }

    private static String formatLawyersContactSummary(List<Lawyer> lawyers) {
        if (lawyers == null || lawyers.isEmpty()) {
            return "N/A";
        }
        StringBuilder sb = new StringBuilder();
        for (Lawyer lawyer : lawyers) {
            if (lawyer == null) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(safeText(lawyer.getEmail(), "N/A"));
            String license = lawyer.getLicenseNumber();
            if (license != null && !license.trim().isEmpty()) {
                sb.append(" (").append(license.trim()).append(')');
            }
        }
        return sb.length() > 0 ? sb.toString() : "N/A";
    }

    private static String safeText(String value, String fallback) {
        return (value != null && !value.trim().isEmpty()) ? value.trim() : fallback;
    }
}
