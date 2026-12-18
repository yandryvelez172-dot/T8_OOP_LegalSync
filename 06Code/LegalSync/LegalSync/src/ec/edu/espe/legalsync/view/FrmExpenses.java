package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import ec.edu.espe.legalsync.utils.ConsoleInputValidator;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.GroupLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * NetBeans JFrame Form managing itemized legal expenses, payment confirmations,
 * and automatic client account status with clear button hierarchy and semantic
 * status pills.
 *
 * @author CodeLex Team, ESPE
 */
public class FrmExpenses extends javax.swing.JFrame {

    private static final long serialVersionUID = 1L;

    private final FrmLegalSync parentMenu;
    private final GuiStorageSession storageSession;
    private final LegalSyncService service;
    private DefaultTableModel caseExpensesModel;
    private DefaultTableModel globalDebtsModel;
    private List<CaseFile> indexedCases = new ArrayList<>();
    private boolean updatingCombo = false;
    private boolean canWrite = false;
    private boolean canExport = false;
    private JButton btnUpdateExpense;
    private JButton btnDeleteExpense;
    private int selectedCaseId = -1;
    private int selectedExpenseId = -1;
    private boolean formDirty = false;
    private boolean suppressDirtyTracking = false;

    public FrmExpenses() {
        this(null, new GuiStorageSession());
    }

    public FrmExpenses(FrmLegalSync parentMenu, GuiStorageSession storageSession) {
        SwingTheme.installLookAndFeel();
        this.parentMenu = parentMenu;
        this.storageSession = storageSession;
        this.service = storageSession.getService();
        initComponents();
        configureForm();
        refreshAllData();
    }

    private void configureForm() {
        setupExpenseCrudButtons();
        if (parentMenu != null) {
            parentMenu.installSecondaryNavigationBar(this, this::confirmCanLeave);
        }
        SwingTheme.applyExecutiveDarkTheme(this);
        SwingTheme.applyWindowIcon(this);

        SwingTheme.stylePrimaryButton(btnAddExpense);
        SwingTheme.stylePrimaryButton(btnExportBillingPdf);
        SwingTheme.styleSecondaryButton(btnExportBillingCsv);
        SwingTheme.styleSecondaryButton(btnMarkPaid);
        SwingTheme.styleSecondaryButton(btnUpdateExpense);
        SwingTheme.styleDangerButton(btnDeleteExpense);
        SwingTheme.styleSecondaryButton(btnPickExpenseDate);
        SwingTheme.styleSecondaryButton(btnBackToMenu);

        lblHeaderTitle.setForeground(SwingTheme.TEXT_PRIMARY);
        lblTotalBilled.setForeground(SwingTheme.TEXT_PRIMARY);
        lblTotalPaid.setForeground(SwingTheme.STATE_ACTIVE_FG);
        lblPendingDebt.setForeground(SwingTheme.TEXT_PRIMARY);

        txtExpenseDate.setText(LocalDate.now().toString());

        SwingTheme.updateConnectionBadge(
                lblConnectionBadge,
                storageSession.isCloudConnected(),
                storageSession.getConnectionBadgeText(),
                storageSession.getStatusDetail()
        );

        caseExpensesModel = SwingTheme.createNonEditableTableModel(
                "Fecha", "Descripción del Gasto", "Monto (USD)",
                "Estado", "ID Caso", "ID"
        );
        tblCaseExpenses.setModel(caseExpensesModel);
        SwingTheme.styleTable(tblCaseExpenses);
        SwingTheme.configureColumnWidths(
                tblCaseExpenses, new int[]{110, 440, 120, 130, 0, 0}, 0
        );
        SwingTheme.hideColumnInView(tblCaseExpenses, 4);
        SwingTheme.hideColumnInView(tblCaseExpenses, 5);

        globalDebtsModel = SwingTheme.createNonEditableTableModel(
                "Juicio", "Cliente", "Facturado",
                "Pagado", "Deuda Pendiente", "Estado de Cuenta", "ID Caso"
        );
        tblGlobalDebts.setModel(globalDebtsModel);
        SwingTheme.styleTable(tblGlobalDebts);
        SwingTheme.configureColumnWidths(
                tblGlobalDebts,
                new int[]{155, 235, 115, 115, 130, 215, 0},
                0
        );
        SwingTheme.hideColumnInView(tblGlobalDebts, 6);

        User current = service.getCurrentUser();
        this.canWrite = current != null && current.hasPermission(Permissible.PERMISSION_WRITE);
        this.canExport = current != null && current.hasPermission(Permissible.PERMISSION_EXPORT_REPORTS);
        btnAddExpense.setEnabled(canWrite);
        btnMarkPaid.setEnabled(false);
        btnUpdateExpense.setEnabled(false);
        btnDeleteExpense.setEnabled(false);
        btnExportBillingPdf.setEnabled(false);
        btnExportBillingCsv.setEnabled(false);
        SwingTheme.configureDatePickerField(txtExpenseDate, btnPickExpenseDate, canWrite);

        tblCaseExpenses.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectedExpenseIntoForm();
                syncMarkPaidButtonState();
            }
        });

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                returnToMenu();
            }
        });

        SwingTheme.attachDirtyListeners(() -> {
            if (!suppressDirtyTracking) {
                formDirty = true;
            }
        }, txtDescription, txtAmount, txtExpenseDate);
    }

    private boolean confirmCanLeave() {
        return !formDirty || SwingTheme.confirmDiscardUnsavedChanges(this);
    }

    private void clearExpenseInputs() {
        suppressDirtyTracking = true;
        try {
            txtDescription.setText("");
            txtAmount.setText("");
            chkPaid.setSelected(false);
            selectedCaseId = -1;
            selectedExpenseId = -1;
            formDirty = false;
        } finally {
            suppressDirtyTracking = false;
        }
    }

    private void setupExpenseCrudButtons() {
        btnUpdateExpense = new JButton("Actualizar Gasto");
        btnUpdateExpense.setToolTipText("Actualizar el gasto seleccionado");
        btnUpdateExpense.addActionListener(e -> updateSelectedExpense());

        btnDeleteExpense = new JButton("Eliminar Gasto");
        btnDeleteExpense.setToolTipText("Eliminar el gasto seleccionado");
        btnDeleteExpense.addActionListener(e -> deleteSelectedExpense());

        JPanel wrapper = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)) {
            @Override
            public int getBaseline(int width, int height) {
                return btnMarkPaid.getBaseline(width, height);
            }
        };
        wrapper.setOpaque(false);
        if (pnlExpenseForm.getLayout() instanceof GroupLayout groupLayout) {
            groupLayout.replace(btnMarkPaid, wrapper);
        }
        wrapper.add(btnMarkPaid);
        wrapper.add(btnUpdateExpense);
        wrapper.add(btnDeleteExpense);
    }

    private void loadSelectedExpenseIntoForm() {
        int viewRow = tblCaseExpenses.getSelectedRow();
        if (viewRow < 0) {
            selectedCaseId = -1;
            selectedExpenseId = -1;
            return;
        }
        int modelRow = tblCaseExpenses.convertRowIndexToModel(viewRow);
        selectedCaseId = (Integer) tblCaseExpenses.getModel().getValueAt(modelRow, 4);
        selectedExpenseId = (Integer) tblCaseExpenses.getModel().getValueAt(modelRow, 5);
        CaseFile cf = service.findCaseById(selectedCaseId);
        if (cf != null) {
            suppressDirtyTracking = true;
            try {
                for (Expense ex : cf.getExpenses()) {
                    if (ex.getExpenseId() == selectedExpenseId) {
                        txtExpenseDate.setText(ex.getExpenseDate() != null
                                ? ex.getExpenseDate().toString() : LocalDate.now().toString());
                        txtDescription.setText(ex.getDescription() != null ? ex.getDescription() : "");
                        txtAmount.setText(String.valueOf(ex.getAmount()));
                        chkPaid.setSelected(ex.isPaid());
                        break;
                    }
                }
                formDirty = false;
            } finally {
                suppressDirtyTracking = false;
            }
        }
    }

    private void updateSelectedExpense() {
        if (selectedCaseId <= 0 || selectedExpenseId <= 0 || tblCaseExpenses.getSelectedRow() < 0) {
            SwingTheme.showValidationWarning(this, "Seleccione un gasto en la tabla para actualizarlo.");
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(txtAmount.getText().trim().replace(',', '.'));
            if (amount <= 0.0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            SwingTheme.showValidationWarning(this, "Ingrese un monto válido mayor a $0.00 (ejemplo: 15.50).");
            return;
        }
        try {
            LocalDate date = ConsoleInputValidator.parseDateStrict(txtExpenseDate.getText().trim());
            Expense updated = service.updateExpense(
                    selectedCaseId, selectedExpenseId,
                    txtDescription.getText().trim(), amount, date, chkPaid.isSelected());
            clearExpenseInputs();
            refreshAllData();
            SwingTheme.showInfo(this, "Gasto actualizado",
                    "Gasto #" + updated.getExpenseId() + " actualizado por "
                    + SwingTheme.formatCurrency(updated.getAmount()));
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }

    private void deleteSelectedExpense() {
        if (selectedCaseId <= 0 || selectedExpenseId <= 0 || tblCaseExpenses.getSelectedRow() < 0) {
            SwingTheme.showValidationWarning(this, "Seleccione un gasto en la tabla para eliminarlo.");
            return;
        }
        if (!SwingTheme.confirm(this, "Eliminar Gasto",
                "¿Está seguro de eliminar el gasto #" + selectedExpenseId + " del expediente?")) {
            return;
        }
        try {
            int deletedId = selectedExpenseId;
            service.deleteExpense(selectedCaseId, selectedExpenseId);
            clearExpenseInputs();
            refreshAllData();
            SwingTheme.showInfo(this, "Gasto eliminado",
                    "El gasto #" + deletedId + " fue eliminado y el saldo fue recalculado.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }

    private void syncMarkPaidButtonState() {
        int viewRow = tblCaseExpenses.getSelectedRow();
        if (!canWrite || viewRow < 0) {
            btnMarkPaid.setEnabled(false);
            btnUpdateExpense.setEnabled(false);
            btnDeleteExpense.setEnabled(false);
            return;
        }
        int modelRow = tblCaseExpenses.convertRowIndexToModel(viewRow);
        String state = String.valueOf(tblCaseExpenses.getModel().getValueAt(modelRow, 3));
        btnMarkPaid.setEnabled("PENDIENTE".equalsIgnoreCase(state));
        btnUpdateExpense.setEnabled(true);
        btnDeleteExpense.setEnabled(true);
    }

    private CaseFile getSelectedCase() {
        int idx = cmbCaseSelector.getSelectedIndex();
        return (idx >= 0 && idx < indexedCases.size()) ? indexedCases.get(idx) : null;
    }

    private void refreshAllData() {
        CaseFile previous = getSelectedCase();
        Integer previousId = (previous != null) ? previous.getCaseId() : null;

        updatingCombo = true;
        indexedCases = new ArrayList<>(service.getCaseFiles());
        cmbCaseSelector.removeAllItems();
        int selectIdx = 0;
        for (int i = 0; i < indexedCases.size(); i++) {
            CaseFile cf = indexedCases.get(i);
            cmbCaseSelector.addItem(cf.getDocketNumber() + " — " + cf.getTitle());
            if (previousId != null && cf.getCaseId() == previousId) {
                selectIdx = i;
            }
        }
        if (!indexedCases.isEmpty()) {
            cmbCaseSelector.setSelectedIndex(selectIdx);
        }
        updatingCombo = false;

        globalDebtsModel.setRowCount(0);
        for (CaseFile cf : indexedCases) {
            globalDebtsModel.addRow(new Object[]{
                cf.getDocketNumber(),
                cf.getClient() != null ? cf.getClient().getName() : "N/A",
                SwingTheme.formatCurrency(cf.calculateTotalBilled()),
                SwingTheme.formatCurrency(cf.calculateTotalPaid()),
                SwingTheme.formatCurrency(cf.calculateTotalDebt()),
                cf.isPaidInFull() ? "PAGADO EN SU TOTALIDAD" : "PENDIENTE",
                cf.getCaseId()
            });
        }

        populateSelectedCaseLedger();
    }

    private void populateSelectedCaseLedger() {
        caseExpensesModel.setRowCount(0);
        CaseFile cf = getSelectedCase();
        if (cf == null) {
            lblTotalBilled.setText("Total Facturado: $0.00");
            lblTotalPaid.setText("Total Pagado: $0.00");
            lblPendingDebt.setText("Deuda Pendiente: $0.00");
            lblPendingDebt.setForeground(SwingTheme.TEXT_PRIMARY);
            lblAccountStatusBadge.setText("SIN EXPEDIENTES");
            lblAccountStatusBadge.setBackground(SwingTheme.BG_CARD);
            lblAccountStatusBadge.setForeground(SwingTheme.TEXT_SECONDARY);
            btnExportBillingPdf.setEnabled(false);
            btnExportBillingCsv.setEnabled(false);
            syncMarkPaidButtonState();
            return;
        }
        btnExportBillingPdf.setEnabled(canExport);
        btnExportBillingCsv.setEnabled(canExport);

        for (Expense ex : cf.getExpenses()) {
            caseExpensesModel.addRow(new Object[]{
                ex.getExpenseDate(),
                ex.getDescription(),
                SwingTheme.formatCurrency(ex.getAmount()),
                ex.isPaid() ? "PAGADO" : "PENDIENTE",
                ex.getCaseId(),
                ex.getExpenseId()
            });
        }

        double pendingDebt = cf.calculateTotalDebt();
        lblTotalBilled.setText("Total Facturado: " + SwingTheme.formatCurrency(cf.calculateTotalBilled()));
        lblTotalPaid.setText("Total Pagado: " + SwingTheme.formatCurrency(cf.calculateTotalPaid()));
        lblPendingDebt.setText("Deuda Pendiente: " + SwingTheme.formatCurrency(pendingDebt));
        lblPendingDebt.setForeground(pendingDebt > 0.005
                ? SwingTheme.STATE_DANGER_FG
                : SwingTheme.TEXT_PRIMARY);

        boolean paidFull = cf.isPaidInFull();
        lblAccountStatusBadge.setText(paidFull ? "PAGADO EN SU TOTALIDAD" : "PENDIENTE");
        lblAccountStatusBadge.setBackground(paidFull ? SwingTheme.CLOUD_BADGE_BG : SwingTheme.LOCAL_BADGE_BG);
        lblAccountStatusBadge.setForeground(paidFull ? SwingTheme.STATE_ACTIVE_FG : SwingTheme.STATE_PENDING_FG);
        syncMarkPaidButtonState();
    }

    private void exportSelectedCaseBillingPdf() {
        CaseFile cf = getSelectedCase();
        if (cf == null) {
            SwingTheme.showValidationWarning(this,
                    "Seleccione un expediente válido para exportar su estado de cuenta PDF.");
            return;
        }
        try {
            String rawCode = (cf.getDocketNumber() != null && !cf.getDocketNumber().trim().isEmpty())
                    ? cf.getDocketNumber().trim()
                    : String.valueOf(cf.getCaseId());
            String safeCode = rawCode.replaceAll("[^A-Za-z0-9._-]", "_");
            String defaultName = "LegalSync_Facturacion_" + safeCode + ".pdf";

            Path pdfPath = ExportDialogs.chooseSavePdfFile(
                    this, "Exportar Facturación del Expediente en PDF", defaultName);
            if (pdfPath == null) {
                return;
            }

            Path savedPdf = service.getReportService().exportCaseBillingPdf(cf, pdfPath);
            ExportDialogs.showExportSuccessDialog(this, savedPdf);
        } catch (LegalSyncException ex) {
            SwingTheme.showFileExportError(this, ex);
        } catch (Exception ex) {
            SwingTheme.showFileExportError(this, ex);
        }
    }

    private void exportSelectedCaseBillingCsv() {
        CaseFile cf = getSelectedCase();
        if (cf == null) {
            SwingTheme.showValidationWarning(this,
                    "Seleccione un expediente válido para exportar su facturación en CSV.");
            return;
        }
        try {
            String rawCode = (cf.getDocketNumber() != null && !cf.getDocketNumber().trim().isEmpty())
                    ? cf.getDocketNumber().trim()
                    : String.valueOf(cf.getCaseId());
            String safeCode = rawCode.replaceAll("[^A-Za-z0-9._-]", "_");
            String defaultName = "LegalSync_Facturacion_" + safeCode + ".csv";

            Path csvPath = ExportDialogs.chooseSaveCsvFile(
                    this, "Exportar Facturación del Expediente en CSV", defaultName);
            if (csvPath == null) {
                return;
            }

            Path savedCsv = service.getReportService().exportCaseBillingCsv(cf, csvPath);
            ExportDialogs.showExportSuccessDialog(this, savedCsv);
        } catch (LegalSyncException ex) {
            SwingTheme.showFileExportError(this, ex);
        } catch (Exception ex) {
            SwingTheme.showFileExportError(this, ex);
        }
    }

    private void returnToMenu() {
        if (!confirmCanLeave()) {
            return;
        }
        if (parentMenu != null) {
            parentMenu.returnFromModule(this);
        } else {
            dispose();
        }
    }

    /**
     * Focuses the itemized expense registration and debt tracking controls.
     */
    public void openForExpenseControl() {
        setTitle("LegalSync — Gastos y Control de Deudas");
        lblHeaderTitle.setText("Gastos y Control de Deudas");
        SwingUtilities.invokeLater(() -> {
            if (canWrite) {
                txtDescription.requestFocusInWindow();
            } else {
                tblCaseExpenses.requestFocusInWindow();
            }
        });
    }

    /**
     * Focuses the per-case account statement and financial summary view,
     * pre-selecting the first case in the global account summary table.
     */
    public void openForAccountStatement() {
        setTitle("LegalSync — Estado de Cuenta por Expediente");
        lblHeaderTitle.setText("Estado de Cuenta por Expediente");
        if (tblGlobalDebts.getRowCount() > 0) {
            tblGlobalDebts.setRowSelectionInterval(0, 0);
            int modelRow = tblGlobalDebts.convertRowIndexToModel(0);
            int caseId = (Integer) tblGlobalDebts.getModel().getValueAt(modelRow, 6);
            for (int i = 0; i < indexedCases.size(); i++) {
                if (indexedCases.get(i).getCaseId() == caseId) {
                    cmbCaseSelector.setSelectedIndex(i);
                    break;
                }
            }
        }
        SwingUtilities.invokeLater(() -> tblGlobalDebts.requestFocusInWindow());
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
        pnlExpenseForm = new javax.swing.JPanel();
        lblCaseSelect = new javax.swing.JLabel();
        cmbCaseSelector = new javax.swing.JComboBox<>();
        lblExpDesc = new javax.swing.JLabel();
        txtDescription = new javax.swing.JTextField();
        lblExpAmount = new javax.swing.JLabel();
        txtAmount = new javax.swing.JTextField();
        lblExpDate = new javax.swing.JLabel();
        txtExpenseDate = new javax.swing.JTextField();
        btnPickExpenseDate = new javax.swing.JButton();
        chkPaid = new javax.swing.JCheckBox();
        btnAddExpense = new javax.swing.JButton();
        btnMarkPaid = new javax.swing.JButton();
        pnlMetrics = new javax.swing.JPanel();
        lblTotalBilled = new javax.swing.JLabel();
        lblTotalPaid = new javax.swing.JLabel();
        lblPendingDebt = new javax.swing.JLabel();
        lblAccountStatusBadge = new javax.swing.JLabel();
        btnExportBillingCsv = new javax.swing.JButton();
        btnExportBillingPdf = new javax.swing.JButton();
        pnlCaseExpenses = new javax.swing.JPanel();
        scrCaseExpenses = new javax.swing.JScrollPane();
        tblCaseExpenses = new javax.swing.JTable();
        pnlGlobalDebts = new javax.swing.JPanel();
        scrGlobalDebts = new javax.swing.JScrollPane();
        tblGlobalDebts = new javax.swing.JTable();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("LegalSync — Gastos y Facturación");
        setMinimumSize(new java.awt.Dimension(1060, 680));

        pnlHeader.setBackground(new java.awt.Color(35, 35, 35));

        lblHeaderTitle.setFont(new java.awt.Font("SansSerif", 1, 18)); // NOI18N
        lblHeaderTitle.setForeground(new java.awt.Color(237, 237, 237));
        lblHeaderTitle.setText("Gastos y Facturación");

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
                .addComponent(lblHeaderTitle)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 450, Short.MAX_VALUE)
                .addComponent(lblConnectionBadge, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(12, 12, 12)
                .addComponent(btnBackToMenu)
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

        pnlExpenseForm.setBackground(new java.awt.Color(38, 38, 41));
        pnlExpenseForm.setBorder(javax.swing.BorderFactory.createTitledBorder("Registro de Gasto"));

        lblCaseSelect.setText("Expediente:");

        cmbCaseSelector.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmbCaseSelectorActionPerformed(evt);
            }
        });

        lblExpDesc.setText("Descripción:");

        lblExpAmount.setText("Monto (USD):");

        lblExpDate.setText("Fecha:");

        btnPickExpenseDate.setText("Elegir");
        btnPickExpenseDate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnPickExpenseDateActionPerformed(evt);
            }
        });

        chkPaid.setText("Ya pagado");

        btnAddExpense.setText("Registrar Gasto");
        btnAddExpense.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnAddExpenseActionPerformed(evt);
            }
        });

        btnMarkPaid.setText("Marcar como Pagado");
        btnMarkPaid.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnMarkPaidActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlExpenseFormLayout = new javax.swing.GroupLayout(pnlExpenseForm);
        pnlExpenseForm.setLayout(pnlExpenseFormLayout);
        pnlExpenseFormLayout.setHorizontalGroup(
            pnlExpenseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlExpenseFormLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlExpenseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(pnlExpenseFormLayout.createSequentialGroup()
                        .addComponent(lblCaseSelect)
                        .addGap(8, 8, 8)
                        .addComponent(cmbCaseSelector, javax.swing.GroupLayout.PREFERRED_SIZE, 380, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(lblExpDesc)
                        .addGap(8, 8, 8)
                        .addComponent(txtDescription, javax.swing.GroupLayout.DEFAULT_SIZE, 360, Short.MAX_VALUE))
                    .addGroup(pnlExpenseFormLayout.createSequentialGroup()
                        .addComponent(lblExpAmount)
                        .addGap(8, 8, 8)
                        .addComponent(txtAmount, javax.swing.GroupLayout.PREFERRED_SIZE, 100, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(14, 14, 14)
                        .addComponent(lblExpDate)
                        .addGap(6, 6, 6)
                        .addComponent(txtExpenseDate, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(6, 6, 6)
                        .addComponent(btnPickExpenseDate)
                        .addGap(14, 14, 14)
                        .addComponent(chkPaid)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 24, Short.MAX_VALUE)
                        .addComponent(btnAddExpense)
                        .addGap(10, 10, 10)
                        .addComponent(btnMarkPaid)))
                .addGap(12, 12, 12))
        );
        pnlExpenseFormLayout.setVerticalGroup(
            pnlExpenseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlExpenseFormLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(pnlExpenseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblCaseSelect)
                    .addComponent(cmbCaseSelector, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblExpDesc)
                    .addComponent(txtDescription, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(10, 10, 10)
                .addGroup(pnlExpenseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblExpAmount)
                    .addComponent(txtAmount, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblExpDate)
                    .addComponent(txtExpenseDate, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnPickExpenseDate)
                    .addComponent(chkPaid)
                    .addComponent(btnAddExpense)
                    .addComponent(btnMarkPaid))
                .addGap(8, 8, 8))
        );

        pnlMetrics.setBackground(new java.awt.Color(38, 38, 41));
        pnlMetrics.setBorder(javax.swing.BorderFactory.createTitledBorder("Resumen del Expediente"));

        lblTotalBilled.setFont(new java.awt.Font("SansSerif", 1, 14)); // NOI18N
        lblTotalBilled.setText("Total Facturado: $0.00");

        lblTotalPaid.setFont(new java.awt.Font("SansSerif", 1, 14)); // NOI18N
        lblTotalPaid.setText("Total Pagado: $0.00");

        lblPendingDebt.setFont(new java.awt.Font("SansSerif", 1, 14)); // NOI18N
        lblPendingDebt.setText("Deuda Pendiente: $0.00");

        lblAccountStatusBadge.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        lblAccountStatusBadge.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lblAccountStatusBadge.setText("SIN SELECCIÓN");
        lblAccountStatusBadge.setOpaque(true);

        btnExportBillingCsv.setText("Exportar Factura CSV");
        btnExportBillingCsv.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnExportBillingCsvActionPerformed(evt);
            }
        });

        btnExportBillingPdf.setText("Exportar Factura PDF");
        btnExportBillingPdf.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnExportBillingPdfActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlMetricsLayout = new javax.swing.GroupLayout(pnlMetrics);
        pnlMetrics.setLayout(pnlMetricsLayout);
        pnlMetricsLayout.setHorizontalGroup(
            pnlMetricsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlMetricsLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addGroup(pnlMetricsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(pnlMetricsLayout.createSequentialGroup()
                        .addComponent(lblTotalBilled, javax.swing.GroupLayout.PREFERRED_SIZE, 220, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(lblTotalPaid, javax.swing.GroupLayout.PREFERRED_SIZE, 210, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(lblPendingDebt, javax.swing.GroupLayout.PREFERRED_SIZE, 225, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(lblAccountStatusBadge, javax.swing.GroupLayout.DEFAULT_SIZE, 220, Short.MAX_VALUE))
                    .addGroup(pnlMetricsLayout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnExportBillingCsv)
                        .addGap(10, 10, 10)
                        .addComponent(btnExportBillingPdf)))
                .addGap(14, 14, 14))
        );
        pnlMetricsLayout.setVerticalGroup(
            pnlMetricsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlMetricsLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(pnlMetricsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(lblTotalBilled)
                    .addComponent(lblTotalPaid)
                    .addComponent(lblPendingDebt)
                    .addComponent(lblAccountStatusBadge, javax.swing.GroupLayout.PREFERRED_SIZE, 26, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlMetricsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnExportBillingCsv)
                    .addComponent(btnExportBillingPdf))
                .addGap(6, 6, 6))
        );

        pnlCaseExpenses.setBackground(new java.awt.Color(38, 38, 41));
        pnlCaseExpenses.setBorder(javax.swing.BorderFactory.createTitledBorder("Gastos del Expediente"));

        scrCaseExpenses.setViewportView(tblCaseExpenses);

        javax.swing.GroupLayout pnlCaseExpensesLayout = new javax.swing.GroupLayout(pnlCaseExpenses);
        pnlCaseExpenses.setLayout(pnlCaseExpensesLayout);
        pnlCaseExpensesLayout.setHorizontalGroup(
            pnlCaseExpensesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCaseExpensesLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addComponent(scrCaseExpenses)
                .addGap(8, 8, 8))
        );
        pnlCaseExpensesLayout.setVerticalGroup(
            pnlCaseExpensesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCaseExpensesLayout.createSequentialGroup()
                .addGap(4, 4, 4)
                .addComponent(scrCaseExpenses, javax.swing.GroupLayout.DEFAULT_SIZE, 155, Short.MAX_VALUE)
                .addGap(6, 6, 6))
        );

        pnlGlobalDebts.setBackground(new java.awt.Color(38, 38, 41));
        pnlGlobalDebts.setBorder(javax.swing.BorderFactory.createTitledBorder("Resumen de Cuentas por Expediente"));

        tblGlobalDebts.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tblGlobalDebtsMouseClicked(evt);
            }
        });
        scrGlobalDebts.setViewportView(tblGlobalDebts);

        javax.swing.GroupLayout pnlGlobalDebtsLayout = new javax.swing.GroupLayout(pnlGlobalDebts);
        pnlGlobalDebts.setLayout(pnlGlobalDebtsLayout);
        pnlGlobalDebtsLayout.setHorizontalGroup(
            pnlGlobalDebtsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlGlobalDebtsLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addComponent(scrGlobalDebts)
                .addGap(8, 8, 8))
        );
        pnlGlobalDebtsLayout.setVerticalGroup(
            pnlGlobalDebtsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlGlobalDebtsLayout.createSequentialGroup()
                .addGap(4, 4, 4)
                .addComponent(scrGlobalDebts, javax.swing.GroupLayout.DEFAULT_SIZE, 145, Short.MAX_VALUE)
                .addGap(6, 6, 6))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(pnlHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlExpenseForm, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(pnlMetrics, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(pnlCaseExpenses, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(pnlGlobalDebts, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(14, 14, 14))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(pnlHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(pnlExpenseForm, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(8, 8, 8)
                .addComponent(pnlMetrics, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(8, 8, 8)
                .addComponent(pnlCaseExpenses, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(pnlGlobalDebts, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(12, 12, 12))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void btnBackToMenuActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBackToMenuActionPerformed
        returnToMenu();
    }//GEN-LAST:event_btnBackToMenuActionPerformed

    private void cmbCaseSelectorActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmbCaseSelectorActionPerformed
        if (!updatingCombo) {
            populateSelectedCaseLedger();
        }
    }//GEN-LAST:event_cmbCaseSelectorActionPerformed

    private void tblGlobalDebtsMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tblGlobalDebtsMouseClicked
        int viewRow = tblGlobalDebts.getSelectedRow();
        if (viewRow >= 0) {
            int modelRow = tblGlobalDebts.convertRowIndexToModel(viewRow);
            int caseId = (Integer) tblGlobalDebts.getModel().getValueAt(modelRow, 6);
            for (int i = 0; i < indexedCases.size(); i++) {
                if (indexedCases.get(i).getCaseId() == caseId) {
                    cmbCaseSelector.setSelectedIndex(i);
                    break;
                }
            }
        }
    }//GEN-LAST:event_tblGlobalDebtsMouseClicked

    private void btnAddExpenseActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnAddExpenseActionPerformed
        CaseFile cf = getSelectedCase();
        if (cf == null) {
            SwingTheme.showValidationWarning(this, "Seleccione un expediente válido.");
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(txtAmount.getText().trim().replace(',', '.'));
            if (amount <= 0.0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            SwingTheme.showValidationWarning(this, "Ingrese un monto válido mayor a $0.00 (ejemplo: 15.50).");
            return;
        }

        try {
            LocalDate date = ConsoleInputValidator.parseDateStrict(txtExpenseDate.getText().trim());
            Expense created = service.getCaseService().addExpense(
                    cf.getCaseId(),
                    txtDescription.getText().trim(),
                    amount,
                    date,
                    chkPaid.isSelected()
            );
            clearExpenseInputs();
            refreshAllData();
            SwingTheme.showInfo(this, "Gasto registrado",
                    "Gasto #" + created.getExpenseId() + " registrado por "
                    + SwingTheme.formatCurrency(created.getAmount()));
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnAddExpenseActionPerformed

    private void btnMarkPaidActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnMarkPaidActionPerformed
        int viewRow = tblCaseExpenses.getSelectedRow();
        if (viewRow < 0) {
            SwingTheme.showValidationWarning(this, "Seleccione un gasto en la tabla superior para marcarlo como pagado.");
            return;
        }
        int modelRow = tblCaseExpenses.convertRowIndexToModel(viewRow);
        String state = String.valueOf(tblCaseExpenses.getModel().getValueAt(modelRow, 3));
        int caseId = (Integer) tblCaseExpenses.getModel().getValueAt(modelRow, 4);
        int expenseId = (Integer) tblCaseExpenses.getModel().getValueAt(modelRow, 5);

        if ("PAGADO".equalsIgnoreCase(state)) {
            SwingTheme.showInfo(this, "Gasto ya pagado", "El gasto seleccionado ya figura como pagado.");
            return;
        }

        try {
            service.markExpenseAsPaid(caseId, expenseId);
            refreshAllData();
            SwingTheme.showInfo(this, "Pago registrado",
                    "El gasto #" + expenseId + " fue marcado como pagado y el saldo del caso fue recalculado.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnMarkPaidActionPerformed

    private void btnPickExpenseDateActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnPickExpenseDateActionPerformed
        if (canWrite && txtExpenseDate.isEnabled()) {
            SwingTheme.showDatePicker(btnPickExpenseDate, txtExpenseDate);
        }
    }//GEN-LAST:event_btnPickExpenseDateActionPerformed

    private void btnExportBillingPdfActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnExportBillingPdfActionPerformed
        exportSelectedCaseBillingPdf();
    }//GEN-LAST:event_btnExportBillingPdfActionPerformed

    private void btnExportBillingCsvActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnExportBillingCsvActionPerformed
        exportSelectedCaseBillingCsv();
    }//GEN-LAST:event_btnExportBillingCsvActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnAddExpense;
    private javax.swing.JButton btnBackToMenu;
    private javax.swing.JButton btnExportBillingCsv;
    private javax.swing.JButton btnExportBillingPdf;
    private javax.swing.JButton btnMarkPaid;
    private javax.swing.JButton btnPickExpenseDate;
    private javax.swing.JCheckBox chkPaid;
    private javax.swing.JComboBox<String> cmbCaseSelector;
    private javax.swing.JLabel lblAccountStatusBadge;
    private javax.swing.JLabel lblCaseSelect;
    private javax.swing.JLabel lblConnectionBadge;
    private javax.swing.JLabel lblExpAmount;
    private javax.swing.JLabel lblExpDate;
    private javax.swing.JLabel lblExpDesc;
    private javax.swing.JLabel lblHeaderTitle;
    private javax.swing.JLabel lblPendingDebt;
    private javax.swing.JLabel lblTotalBilled;
    private javax.swing.JLabel lblTotalPaid;
    private javax.swing.JPanel pnlCaseExpenses;
    private javax.swing.JPanel pnlExpenseForm;
    private javax.swing.JPanel pnlGlobalDebts;
    private javax.swing.JPanel pnlHeader;
    private javax.swing.JPanel pnlMetrics;
    private javax.swing.JScrollPane scrCaseExpenses;
    private javax.swing.JScrollPane scrGlobalDebts;
    private javax.swing.JTable tblCaseExpenses;
    private javax.swing.JTable tblGlobalDebts;
    private javax.swing.JTextField txtAmount;
    private javax.swing.JTextField txtDescription;
    private javax.swing.JTextField txtExpenseDate;
    // End of variables declaration//GEN-END:variables
}
