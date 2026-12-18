package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * NetBeans JFrame Form providing tabular report previews, CSV and PDF export,
 * direct table printing, and the role-protected chronological audit trail.
 *
 * @author CodeLex Team, ESPE
 */
public class FrmReportsAudit extends javax.swing.JFrame {

    private static final long serialVersionUID = 1L;

    /**
     * Opening mode controlling whether {@code FrmReportsAudit} displays both
     * tabs or removes the {@code JTabbedPane} to display a single dedicated view.
     */
    public enum ViewMode {
        ALL_TABS,
        REPORTS_ONLY,
        AUDIT_ONLY
    }

    private final FrmLegalSync parentMenu;
    private final GuiStorageSession storageSession;
    private final LegalSyncService service;
    private final ViewMode viewMode;
    private DefaultTableModel auditModel;
    private boolean showingBillingReport = false;

    public FrmReportsAudit() {
        this(null, new GuiStorageSession(), ViewMode.ALL_TABS, 0);
    }

    public FrmReportsAudit(FrmLegalSync parentMenu, GuiStorageSession storageSession, int initialTab) {
        this(parentMenu, storageSession, ViewMode.ALL_TABS, initialTab);
    }

    public FrmReportsAudit(FrmLegalSync parentMenu, GuiStorageSession storageSession, ViewMode viewMode) {
        this(parentMenu, storageSession,
                viewMode != null ? viewMode : ViewMode.ALL_TABS,
                viewMode == ViewMode.AUDIT_ONLY ? 1 : 0);
    }

    private FrmReportsAudit(FrmLegalSync parentMenu, GuiStorageSession storageSession,
            ViewMode viewMode, int initialTab) {
        SwingTheme.installLookAndFeel();
        this.parentMenu = parentMenu;
        this.storageSession = storageSession;
        this.service = storageSession.getService();
        this.viewMode = (viewMode != null) ? viewMode : ViewMode.ALL_TABS;
        initComponents();
        configureForm(initialTab);
        refreshAllData();
    }

    private void configureForm(int initialTab) {
        if (parentMenu != null) {
            parentMenu.installSecondaryNavigationBar(this, () -> true);
        }
        SwingTheme.applyExecutiveDarkTheme(this);
        SwingTheme.applyWindowIcon(this);

        SwingTheme.stylePrimaryButton(btnExportPdf);
        SwingTheme.styleSecondaryButton(btnExportBoth);
        SwingTheme.styleSecondaryButton(btnPreviewCases);
        SwingTheme.styleSecondaryButton(btnPreviewBilling);
        SwingTheme.styleSecondaryButton(btnExportToFolder);
        SwingTheme.styleSecondaryButton(btnPrintTable);
        SwingTheme.styleSecondaryButton(btnFilterAudit);
        SwingTheme.styleSecondaryButton(btnClearAuditFilter);
        SwingTheme.styleSecondaryButton(btnBackToMenu);
        btnBackToMenu.setMinimumSize(btnBackToMenu.getPreferredSize());

        btnExportBoth.setToolTipText("Regenerar y actualizar los reportes CSV del sistema");
        btnExportToFolder.setToolTipText("Exportar el reporte activo en formato CSV");
        btnExportPdf.setToolTipText("Exportar el reporte activo en formato PDF oficial");

        lblHeaderTitle.setForeground(SwingTheme.TEXT_PRIMARY);
        lblCsvPathInfo.setForeground(SwingTheme.TEXT_SECONDARY);
        lblAuditCount.setForeground(SwingTheme.TEXT_SECONDARY);

        SwingTheme.updateConnectionBadge(
                lblConnectionBadge,
                storageSession.isCloudConnected(),
                storageSession.getConnectionBadgeText(),
                storageSession.getStatusDetail()
        );

        tblCsvPreview.setModel(SwingTheme.createNonEditableTableModel("Reporte", "Estado"));
        SwingTheme.styleTable(tblCsvPreview);

        auditModel = SwingTheme.createNonEditableTableModel(
                "Fecha y Hora", "Usuario", "Rol",
                "Expediente / Referencia", "Acción Registrada", "#"
        );
        tblAudit.setModel(auditModel);
        SwingTheme.styleTable(tblAudit);
        SwingTheme.configureColumnWidths(
                tblAudit, new int[]{150, 200, 140, 160, 320, 55}, 1
        );

        txtAuditFilter.setToolTipText("Filtrar por usuario, rol, juicio o acción");
        txtAuditFilter.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                loadAuditTable();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                loadAuditTable();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                loadAuditTable();
            }
        });

        applyVisualRbac();
        User current = service.getCurrentUser();
        boolean canViewAudit = current != null && current.hasPermission(Permissible.PERMISSION_VIEW_AUDIT);
        applyViewMode(initialTab, canViewAudit);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                returnToMenu();
            }
        });
    }

    private void applyViewMode(int initialTab, boolean canViewAudit) {
        if (viewMode == ViewMode.REPORTS_ONLY) {
            showSinglePanelWithoutTabs(pnlCsvTab, "Reportes Oficiales");
        } else if (viewMode == ViewMode.AUDIT_ONLY) {
            if (canViewAudit) {
                showSinglePanelWithoutTabs(pnlAuditTab, "Bitácora de Auditoría");
            } else {
                showSinglePanelWithoutTabs(pnlCsvTab, "Reportes Oficiales");
            }
        } else {
            if (initialTab == 1 && canViewAudit) {
                tbdReportsAudit.setSelectedIndex(1);
            } else {
                tbdReportsAudit.setSelectedIndex(0);
            }
        }
    }

    private void showSinglePanelWithoutTabs(javax.swing.JPanel targetPanel, String sectionTitle) {
        tbdReportsAudit.removeAll();
        if (getContentPane().getLayout() instanceof javax.swing.GroupLayout groupLayout) {
            groupLayout.replace(tbdReportsAudit, targetPanel);
        } else {
            getContentPane().remove(tbdReportsAudit);
            getContentPane().add(targetPanel);
        }
        setTitle("LegalSync — " + sectionTitle);
        lblHeaderTitle.setText(sectionTitle);
        getContentPane().revalidate();
        getContentPane().repaint();
    }

    private void applyVisualRbac() {
        User user = service.getCurrentUser();
        boolean canExport = user != null && user.hasPermission(Permissible.PERMISSION_EXPORT_REPORTS);
        boolean canViewAudit = user != null && user.hasPermission(Permissible.PERMISSION_VIEW_AUDIT);

        btnExportBoth.setEnabled(canExport);
        btnPreviewCases.setEnabled(canExport);
        btnPreviewBilling.setEnabled(canExport);
        btnExportToFolder.setEnabled(canExport);
        btnExportPdf.setEnabled(canExport);
        btnPrintTable.setEnabled(canExport);

        if (tbdReportsAudit.getTabCount() > 1) {
            tbdReportsAudit.setEnabledAt(1, canViewAudit);
            if (!canViewAudit) {
                tbdReportsAudit.setToolTipTextAt(1,
                        "Disponible únicamente para Director Principal y Socios.");
                if (tbdReportsAudit.getSelectedIndex() == 1) {
                    tbdReportsAudit.setSelectedIndex(0);
                }
            } else {
                tbdReportsAudit.setToolTipTextAt(1, "Consultar historial de actividad del sistema");
            }
        }
    }

    private void refreshAllData() {
        applyVisualRbac();
        if (Files.exists(storageSession.getCasesReportPath())) {
            showingBillingReport = false;
            loadCsvPreviewQuietly(storageSession.getCasesReportPath());
        }
        User user = service.getCurrentUser();
        if (user != null && user.hasPermission(Permissible.PERMISSION_VIEW_AUDIT)) {
            loadAuditTable();
        }
    }

    private void exportBothCsvReports() {
        try {
            List<Path> generated = service.getReportService().exportAllReports();
            showingBillingReport = false;
            loadCsvPreviewQuietly(storageSession.getCasesReportPath());
            refreshAuditIfVisible();
            StringBuilder sb = new StringBuilder("Reportes CSV actualizados correctamente:\n\n");
            for (Path p : generated) {
                sb.append("• ").append(p.toAbsolutePath()).append("\n");
            }
            SwingTheme.showInfo(this, "Reportes actualizados", sb.toString());
        } catch (LegalSyncException ex) {
            SwingTheme.showFileExportError(this, ex);
        }
    }

    private void exportCopyToChosenDirectory() {
        String defaultName = showingBillingReport
                ? "LegalSync_Facturacion_Deudas.csv"
                : "LegalSync_Expedientes.csv";
        Path targetCsv = ExportDialogs.chooseSaveCsvFile(
                this, "Guardar reporte en CSV", defaultName);
        if (targetCsv == null) {
            return;
        }
        try {
            Path generated = showingBillingReport
                    ? service.getReportService().exportBillingReport()
                    : service.getReportService().exportCasesReport();
            Files.copy(generated, targetCsv, StandardCopyOption.REPLACE_EXISTING);
            loadCsvPreviewQuietly(generated);
            refreshAuditIfVisible();
            ExportDialogs.showExportSuccessDialog(this, targetCsv);
        } catch (LegalSyncException ex) {
            SwingTheme.showFileExportError(this, ex);
        } catch (Exception ex) {
            SwingTheme.showFileExportError(this, ex);
        }
    }

    private void exportActiveReportToPdf() {
        try {
            Path activeCsv = showingBillingReport
                    ? storageSession.getBillingReportPath()
                    : storageSession.getCasesReportPath();
            if (!Files.exists(activeCsv)) {
                if (showingBillingReport) {
                    service.getReportService().exportBillingReport();
                } else {
                    service.getReportService().exportCasesReport();
                }
                loadCsvPreviewQuietly(activeCsv);
            }

            List<String[]> csvRows = service.getReportService().readCsvReport(activeCsv);
            if (csvRows.isEmpty()) {
                SwingTheme.showValidationWarning(this, "No hay datos disponibles para generar el reporte PDF.");
                return;
            }

            String defaultName = showingBillingReport
                    ? "LegalSync_Facturacion_Deudas.pdf"
                    : "LegalSync_Expedientes.pdf";
            Path pdfPath = ExportDialogs.chooseSavePdfFile(
                    this, "Guardar reporte en PDF", defaultName);
            if (pdfPath == null) {
                return;
            }

            String[] headers = csvRows.get(0);
            List<String[]> dataRows = (csvRows.size() > 1)
                    ? csvRows.subList(1, csvRows.size())
                    : List.of();
            String reportTitle = showingBillingReport
                    ? "Reporte Financiero de Facturación, Gastos y Deudas"
                    : "Reporte Consolidado de Expedientes Judiciales";
            List<String> summaryLines = buildExecutiveSummary(showingBillingReport);

            Path savedPdf = service.getReportService().exportReportToPdf(
                    pdfPath, reportTitle, headers, dataRows, summaryLines);
            refreshAuditIfVisible();
            ExportDialogs.showExportSuccessDialog(this, savedPdf);
        } catch (LegalSyncException ex) {
            SwingTheme.showFileExportError(this, ex);
        } catch (Exception ex) {
            SwingTheme.showFileExportError(this, ex);
        }
    }

    private void printActiveTable() {
        try {
            if (tblCsvPreview.getColumnCount() <= 2 && tblCsvPreview.getRowCount() == 0) {
                loadCsvPreview(storageSession.getCasesReportPath(), false);
            }
            if (tblCsvPreview.getRowCount() == 0) {
                SwingTheme.showValidationWarning(this,
                        "No existen filas en la tabla para imprimir. Seleccione primero un reporte.");
                return;
            }

            String title = showingBillingReport
                    ? "LegalSync — Reporte de Facturación y Deudas"
                    : "LegalSync — Reporte de Expedientes Judiciales";
            MessageFormat headerFormat = new MessageFormat(title);
            MessageFormat footerFormat = new MessageFormat("Página {0} — Estudio Jurídico TJA");

            boolean completed = tblCsvPreview.print(
                    JTable.PrintMode.FIT_WIDTH,
                    headerFormat,
                    footerFormat,
                    true,
                    null,
                    true
            );
            if (completed) {
                SwingTheme.showInfo(this, "Impresión enviada",
                        "La tabla se envió correctamente al servicio de impresión.");
            }
        } catch (Exception ex) {
            SwingTheme.showUnexpectedError(this, ex);
        }
    }

    private List<String> buildExecutiveSummary(boolean billing) {
        List<CaseFile> cases = service.getCaseFiles();
        int activeCount = 0;
        int passiveCount = 0;
        double totalBilled = 0.0;
        double totalPaid = 0.0;
        double totalDebt = 0.0;

        for (CaseFile cf : cases) {
            if (cf.getStatus() == CaseStatus.ACTIVE) {
                activeCount++;
            } else if (cf.getStatus() == CaseStatus.PASSIVE) {
                passiveCount++;
            }
            totalBilled += cf.calculateTotalBilled();
            totalPaid += cf.calculateTotalPaid();
            totalDebt += cf.calculateTotalDebt();
        }

        List<String> lines = new ArrayList<>();
        lines.add("Total de expedientes registrados: " + cases.size()
                + "  (Activos: " + activeCount + " | Pasivos: " + passiveCount + ")");
        if (billing) {
            lines.add(String.format(Locale.US,
                    "Total Facturado: $%.2f   |   Total Pagado: $%.2f   |   Deuda Total Pendiente: $%.2f",
                    totalBilled, totalPaid, totalDebt));
        } else {
            lines.add(String.format(Locale.US,
                    "Deuda Pendiente Acumulada: $%.2f   |   Estado General: %s",
                    totalDebt, totalDebt <= 0.005 ? "PAGADO EN SU TOTALIDAD" : "CON SALDOS PENDIENTES"));
        }
        return lines;
    }

    private void refreshAuditIfVisible() {
        User user = service.getCurrentUser();
        if (user != null && user.hasPermission(Permissible.PERMISSION_VIEW_AUDIT)) {
            loadAuditTable();
        }
    }

    private void loadCsvPreview(Path csvPath, boolean billingReport) {
        try {
            showingBillingReport = billingReport;
            if (!Files.exists(csvPath)) {
                if (billingReport) {
                    service.getReportService().exportBillingReport();
                } else {
                    service.getReportService().exportCasesReport();
                }
            }
            loadCsvPreviewQuietly(csvPath);
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }

    private void loadCsvPreviewQuietly(Path csvPath) {
        try {
            List<String[]> rows = service.getReportService().readCsvReport(csvPath);
            if (rows.isEmpty()) {
                return;
            }
            String[] rawHeaders = rows.get(0);
            boolean rotateFirstIdToEnd = rawHeaders.length > 1
                    && rawHeaders[0] != null
                    && rawHeaders[0].trim().toUpperCase(Locale.ROOT).startsWith("ID");

            String[] displayHeaders = rotateFirstIdToEnd ? rotateLeftOne(rawHeaders) : rawHeaders;
            DefaultTableModel dynamicModel = SwingTheme.createNonEditableTableModel(displayHeaders);
            for (int i = 1; i < rows.size(); i++) {
                String[] rawRow = rows.get(i);
                dynamicModel.addRow(rotateFirstIdToEnd ? rotateLeftOne(rawRow) : rawRow);
            }
            tblCsvPreview.setModel(dynamicModel);
            SwingTheme.styleTable(tblCsvPreview);

            int[] widths = new int[displayHeaders.length];
            for (int i = 0; i < displayHeaders.length; i++) {
                String h = displayHeaders[i] != null ? displayHeaders[i].toLowerCase(Locale.ROOT) : "";
                if (h.contains("financiero") || h.contains("cuenta")) {
                    widths[i] = 210;
                } else if (h.contains("título") || h.contains("titulo") || h.contains("cliente") || h.contains("abogado")) {
                    widths[i] = 175;
                } else if (h.startsWith("id")) {
                    widths[i] = 65;
                } else {
                    widths[i] = 120;
                }
            }
            SwingTheme.configureColumnWidths(tblCsvPreview, widths, rotateFirstIdToEnd ? 1 : 0);

            String label = showingBillingReport ? "Reporte de Facturación" : "Reporte de Expedientes";
            lblCsvPathInfo.setText(label + " — " + (rows.size() - 1) + " registro(s)");
            lblCsvPathInfo.setToolTipText("Archivo CSV: " + csvPath.toAbsolutePath());
        } catch (LegalSyncException ignored) {
            // Ignored during background refresh when report is not yet generated
        }
    }

    private static String[] rotateLeftOne(String[] values) {
        if (values == null || values.length <= 1) {
            return values;
        }
        String[] rotated = new String[values.length];
        System.arraycopy(values, 1, rotated, 0, values.length - 1);
        rotated[values.length - 1] = values[0];
        return rotated;
    }

    private void loadAuditTable() {
        if (auditModel == null) {
            return;
        }
        User user = service.getCurrentUser();
        if (user == null || !user.hasPermission(Permissible.PERMISSION_VIEW_AUDIT)) {
            auditModel.setRowCount(0);
            lblAuditCount.setText("Acceso restringido");
            return;
        }

        try {
            List<AuditEntry> entries = service.getAuditLog();
            String query = txtAuditFilter.getText().trim().toLowerCase(Locale.ROOT);
            auditModel.setRowCount(0);

            int shown = 0;
            for (int i = entries.size() - 1; i >= 0; i--) {
                AuditEntry entry = entries.get(i);
                String timeText = (entry.getDateTime() != null)
                        ? entry.getDateTime().format(AuditEntry.DISPLAY_FORMATTER) : "N/A";
                String roleText = (entry.getRole() != null)
                        ? entry.getRole().getDisplayName() : "Sistema";
                String email = entry.getUserEmail();
                String docket = entry.getDocketNumber();
                String action = entry.getAction();

                if (!query.isEmpty()) {
                    boolean match = containsIgnoreCase(email, query)
                            || containsIgnoreCase(roleText, query)
                            || containsIgnoreCase(docket, query)
                            || containsIgnoreCase(action, query)
                            || containsIgnoreCase(timeText, query);
                    if (!match) {
                        continue;
                    }
                }

                auditModel.addRow(new Object[]{
                    timeText,
                    email,
                    roleText,
                    docket,
                    action,
                    i + 1
                });
                shown++;
            }
            lblAuditCount.setText("Mostrando " + shown + " de " + entries.size() + " eventos");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }

    private static boolean containsIgnoreCase(String text, String query) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(query);
    }

    private void returnToMenu() {
        if (parentMenu != null) {
            parentMenu.returnFromModule(this);
        } else {
            dispose();
        }
    }

    /**
     * Selects the Reports tab and loads the consolidated judicial cases CSV
     * report preview when authorized by RBAC.
     */
    public void openCasesReportPreview() {
        if (tbdReportsAudit.getTabCount() > 0) {
            tbdReportsAudit.setSelectedIndex(0);
        }
        User user = service.getCurrentUser();
        if (user != null && user.hasPermission(Permissible.PERMISSION_EXPORT_REPORTS)) {
            loadCsvPreview(storageSession.getCasesReportPath(), false);
        }
        SwingUtilities.invokeLater(() -> btnExportToFolder.requestFocusInWindow());
    }

    /**
     * Selects the Reports tab and loads the global billing and pending debts
     * report preview when authorized by RBAC.
     */
    public void openGlobalBillingReportPreview() {
        if (tbdReportsAudit.getTabCount() > 0) {
            tbdReportsAudit.setSelectedIndex(0);
        }
        User user = service.getCurrentUser();
        if (user != null && user.hasPermission(Permissible.PERMISSION_EXPORT_REPORTS)) {
            loadCsvPreview(storageSession.getBillingReportPath(), true);
        }
        SwingUtilities.invokeLater(() -> btnPreviewBilling.requestFocusInWindow());
    }

    /**
     * Selects the Reports tab, ensures an official report preview is loaded,
     * and focuses the primary PDF export action button.
     */
    public void openOfficialPdfExportTab() {
        if (tbdReportsAudit.getTabCount() > 0) {
            tbdReportsAudit.setSelectedIndex(0);
        }
        User user = service.getCurrentUser();
        if (user != null && user.hasPermission(Permissible.PERMISSION_EXPORT_REPORTS)
                && tblCsvPreview.getRowCount() == 0) {
            loadCsvPreview(storageSession.getCasesReportPath(), false);
        }
        SwingUtilities.invokeLater(() -> btnExportPdf.requestFocusInWindow());
    }

    /**
     * Selects the Audit Log tab directly when the authenticated user holds
     * {@link Permissible#PERMISSION_VIEW_AUDIT} and focuses the filter input.
     */
    public void openAuditLogTab() {
        User user = service.getCurrentUser();
        if (user != null && user.hasPermission(Permissible.PERMISSION_VIEW_AUDIT)) {
            if (tbdReportsAudit.getTabCount() > 1) {
                tbdReportsAudit.setSelectedIndex(1);
            }
            loadAuditTable();
            SwingUtilities.invokeLater(() -> txtAuditFilter.requestFocusInWindow());
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        pnlHeader = new javax.swing.JPanel();
        lblHeaderTitle = new javax.swing.JLabel();
        lblConnectionBadge = new javax.swing.JLabel();
        btnBackToMenu = new javax.swing.JButton();
        tbdReportsAudit = new javax.swing.JTabbedPane();
        pnlCsvTab = new javax.swing.JPanel();
        pnlCsvToolbar = new javax.swing.JPanel();
        btnPreviewCases = new javax.swing.JButton();
        btnPreviewBilling = new javax.swing.JButton();
        btnExportBoth = new javax.swing.JButton();
        btnExportToFolder = new javax.swing.JButton();
        btnPrintTable = new javax.swing.JButton();
        btnExportPdf = new javax.swing.JButton();
        lblCsvPathInfo = new javax.swing.JLabel();
        scrCsvPreview = new javax.swing.JScrollPane();
        tblCsvPreview = new javax.swing.JTable();
        pnlAuditTab = new javax.swing.JPanel();
        pnlAuditToolbar = new javax.swing.JPanel();
        lblAuditSearch = new javax.swing.JLabel();
        txtAuditFilter = new javax.swing.JTextField();
        btnFilterAudit = new javax.swing.JButton();
        btnClearAuditFilter = new javax.swing.JButton();
        lblAuditCount = new javax.swing.JLabel();
        scrAudit = new javax.swing.JScrollPane();
        tblAudit = new javax.swing.JTable();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("LegalSync — Reportes");
        setMinimumSize(new java.awt.Dimension(1060, 660));

        pnlHeader.setBackground(new java.awt.Color(35, 35, 35));

        lblHeaderTitle.setFont(new java.awt.Font("SansSerif", 1, 18)); // NOI18N
        lblHeaderTitle.setForeground(new java.awt.Color(237, 237, 237));
        lblHeaderTitle.setText("Reportes y Auditoría");

        lblConnectionBadge.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        lblConnectionBadge.setForeground(new java.awt.Color(74, 222, 128));
        lblConnectionBadge.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        lblConnectionBadge.setText("● Conectado");

        btnBackToMenu.setText("Volver al Menú");
        btnBackToMenu.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnBackToMenuActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlHeaderLayout = new javax.swing.GroupLayout(pnlHeader);
        pnlHeader.setLayout(pnlHeaderLayout);
        pnlHeaderLayout.setHorizontalGroup(
            pnlHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlHeaderLayout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addComponent(lblHeaderTitle, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(12, 12, 12)
                .addComponent(lblConnectionBadge, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(12, 12, 12)
                .addComponent(btnBackToMenu, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(20, 20, 20))
        );
        pnlHeaderLayout.setVerticalGroup(
            pnlHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlHeaderLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(lblHeaderTitle)
                    .addComponent(lblConnectionBadge)
                    .addComponent(btnBackToMenu))
                .addGap(12, 12, 12))
        );

        tbdReportsAudit.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                tbdReportsAuditStateChanged(evt);
            }
        });

        pnlCsvTab.setBackground(new java.awt.Color(28, 28, 30));

        pnlCsvToolbar.setBackground(new java.awt.Color(38, 38, 41));
        pnlCsvToolbar.setBorder(javax.swing.BorderFactory.createTitledBorder("Generación y Exportación de Reportes"));

        btnPreviewCases.setText("Ver Expedientes");
        btnPreviewCases.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnPreviewCasesActionPerformed(evt);
            }
        });

        btnPreviewBilling.setText("Ver Facturación");
        btnPreviewBilling.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnPreviewBillingActionPerformed(evt);
            }
        });

        btnExportBoth.setText("Actualizar");
        btnExportBoth.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnExportBothActionPerformed(evt);
            }
        });

        btnExportToFolder.setText("Exportar CSV");
        btnExportToFolder.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnExportToFolderActionPerformed(evt);
            }
        });

        btnPrintTable.setText("Imprimir");
        btnPrintTable.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnPrintTableActionPerformed(evt);
            }
        });

        btnExportPdf.setText("Exportar PDF");
        btnExportPdf.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnExportPdfActionPerformed(evt);
            }
        });

        lblCsvPathInfo.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblCsvPathInfo.setText("Seleccione una vista o exporte el reporte actual.");

        javax.swing.GroupLayout pnlCsvToolbarLayout = new javax.swing.GroupLayout(pnlCsvToolbar);
        pnlCsvToolbar.setLayout(pnlCsvToolbarLayout);
        pnlCsvToolbarLayout.setHorizontalGroup(
            pnlCsvToolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCsvToolbarLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlCsvToolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(pnlCsvToolbarLayout.createSequentialGroup()
                        .addComponent(btnPreviewCases)
                        .addGap(6, 6, 6)
                        .addComponent(btnPreviewBilling)
                        .addGap(6, 6, 6)
                        .addComponent(btnExportBoth)
                        .addGap(6, 6, 6)
                        .addComponent(btnExportToFolder)
                        .addGap(6, 6, 6)
                        .addComponent(btnPrintTable)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 16, Short.MAX_VALUE)
                        .addComponent(btnExportPdf))
                    .addComponent(lblCsvPathInfo, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(12, 12, 12))
        );
        pnlCsvToolbarLayout.setVerticalGroup(
            pnlCsvToolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCsvToolbarLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(pnlCsvToolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnPreviewCases)
                    .addComponent(btnPreviewBilling)
                    .addComponent(btnExportBoth)
                    .addComponent(btnExportToFolder)
                    .addComponent(btnPrintTable)
                    .addComponent(btnExportPdf))
                .addGap(8, 8, 8)
                .addComponent(lblCsvPathInfo)
                .addGap(6, 6, 6))
        );

        tblCsvPreview.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Reporte", "Estado"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        scrCsvPreview.setViewportView(tblCsvPreview);

        javax.swing.GroupLayout pnlCsvTabLayout = new javax.swing.GroupLayout(pnlCsvTab);
        pnlCsvTab.setLayout(pnlCsvTabLayout);
        pnlCsvTabLayout.setHorizontalGroup(
            pnlCsvTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCsvTabLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlCsvTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlCsvToolbar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(scrCsvPreview))
                .addGap(12, 12, 12))
        );
        pnlCsvTabLayout.setVerticalGroup(
            pnlCsvTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCsvTabLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addComponent(pnlCsvToolbar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(scrCsvPreview, javax.swing.GroupLayout.DEFAULT_SIZE, 385, Short.MAX_VALUE)
                .addGap(10, 10, 10))
        );

        tbdReportsAudit.addTab("Reportes", pnlCsvTab);

        pnlAuditTab.setBackground(new java.awt.Color(28, 28, 30));

        pnlAuditToolbar.setBackground(new java.awt.Color(38, 38, 41));
        pnlAuditToolbar.setBorder(javax.swing.BorderFactory.createTitledBorder("Filtro de Bitácora"));

        lblAuditSearch.setText("Buscar en bitácora:");

        btnFilterAudit.setText("Filtrar");
        btnFilterAudit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnFilterAuditActionPerformed(evt);
            }
        });

        btnClearAuditFilter.setText("Limpiar");
        btnClearAuditFilter.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnClearAuditFilterActionPerformed(evt);
            }
        });

        lblAuditCount.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        lblAuditCount.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        lblAuditCount.setText("0 eventos");

        javax.swing.GroupLayout pnlAuditToolbarLayout = new javax.swing.GroupLayout(pnlAuditToolbar);
        pnlAuditToolbar.setLayout(pnlAuditToolbarLayout);
        pnlAuditToolbarLayout.setHorizontalGroup(
            pnlAuditToolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlAuditToolbarLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addComponent(lblAuditSearch)
                .addGap(8, 8, 8)
                .addComponent(txtAuditFilter, javax.swing.GroupLayout.PREFERRED_SIZE, 280, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(btnFilterAudit)
                .addGap(8, 8, 8)
                .addComponent(btnClearAuditFilter)
                .addGap(18, 18, 18)
                .addComponent(lblAuditCount, javax.swing.GroupLayout.DEFAULT_SIZE, 240, Short.MAX_VALUE)
                .addGap(12, 12, 12))
        );
        pnlAuditToolbarLayout.setVerticalGroup(
            pnlAuditToolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlAuditToolbarLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(pnlAuditToolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblAuditSearch)
                    .addComponent(txtAuditFilter, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnFilterAudit)
                    .addComponent(btnClearAuditFilter)
                    .addComponent(lblAuditCount))
                .addGap(8, 8, 8))
        );

        tblAudit.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Fecha y Hora", "Usuario", "Rol", "Expediente / Referencia", "Acción Registrada", "#"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        scrAudit.setViewportView(tblAudit);

        javax.swing.GroupLayout pnlAuditTabLayout = new javax.swing.GroupLayout(pnlAuditTab);
        pnlAuditTab.setLayout(pnlAuditTabLayout);
        pnlAuditTabLayout.setHorizontalGroup(
            pnlAuditTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlAuditTabLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlAuditTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlAuditToolbar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(scrAudit))
                .addGap(12, 12, 12))
        );
        pnlAuditTabLayout.setVerticalGroup(
            pnlAuditTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlAuditTabLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addComponent(pnlAuditToolbar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(scrAudit, javax.swing.GroupLayout.DEFAULT_SIZE, 405, Short.MAX_VALUE)
                .addGap(10, 10, 10))
        );

        tbdReportsAudit.addTab("Bitácora de Auditoría", pnlAuditTab);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(pnlHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(tbdReportsAudit)
                .addGap(14, 14, 14))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(pnlHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(tbdReportsAudit)
                .addGap(12, 12, 12))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void btnBackToMenuActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBackToMenuActionPerformed
        returnToMenu();
    }//GEN-LAST:event_btnBackToMenuActionPerformed

    private void tbdReportsAuditStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_tbdReportsAuditStateChanged
        if (tbdReportsAudit.getSelectedIndex() == 1) {
            loadAuditTable();
        }
    }//GEN-LAST:event_tbdReportsAuditStateChanged

    private void btnExportBothActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnExportBothActionPerformed
        exportBothCsvReports();
    }//GEN-LAST:event_btnExportBothActionPerformed

    private void btnPreviewCasesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnPreviewCasesActionPerformed
        loadCsvPreview(storageSession.getCasesReportPath(), false);
    }//GEN-LAST:event_btnPreviewCasesActionPerformed

    private void btnPreviewBillingActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnPreviewBillingActionPerformed
        loadCsvPreview(storageSession.getBillingReportPath(), true);
    }//GEN-LAST:event_btnPreviewBillingActionPerformed

    private void btnExportToFolderActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnExportToFolderActionPerformed
        exportCopyToChosenDirectory();
    }//GEN-LAST:event_btnExportToFolderActionPerformed

    private void btnExportPdfActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnExportPdfActionPerformed
        exportActiveReportToPdf();
    }//GEN-LAST:event_btnExportPdfActionPerformed

    private void btnPrintTableActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnPrintTableActionPerformed
        printActiveTable();
    }//GEN-LAST:event_btnPrintTableActionPerformed

    private void btnFilterAuditActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnFilterAuditActionPerformed
        loadAuditTable();
    }//GEN-LAST:event_btnFilterAuditActionPerformed

    private void btnClearAuditFilterActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnClearAuditFilterActionPerformed
        txtAuditFilter.setText("");
        loadAuditTable();
    }//GEN-LAST:event_btnClearAuditFilterActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnBackToMenu;
    private javax.swing.JButton btnClearAuditFilter;
    private javax.swing.JButton btnExportBoth;
    private javax.swing.JButton btnExportPdf;
    private javax.swing.JButton btnExportToFolder;
    private javax.swing.JButton btnFilterAudit;
    private javax.swing.JButton btnPreviewBilling;
    private javax.swing.JButton btnPreviewCases;
    private javax.swing.JButton btnPrintTable;
    private javax.swing.JLabel lblAuditCount;
    private javax.swing.JLabel lblAuditSearch;
    private javax.swing.JLabel lblConnectionBadge;
    private javax.swing.JLabel lblCsvPathInfo;
    private javax.swing.JLabel lblHeaderTitle;
    private javax.swing.JPanel pnlAuditTab;
    private javax.swing.JPanel pnlAuditToolbar;
    private javax.swing.JPanel pnlCsvTab;
    private javax.swing.JPanel pnlCsvToolbar;
    private javax.swing.JPanel pnlHeader;
    private javax.swing.JScrollPane scrAudit;
    private javax.swing.JScrollPane scrCsvPreview;
    private javax.swing.JTabbedPane tbdReportsAudit;
    private javax.swing.JTable tblAudit;
    private javax.swing.JTable tblCsvPreview;
    private javax.swing.JTextField txtAuditFilter;
    // End of variables declaration//GEN-END:variables
}
