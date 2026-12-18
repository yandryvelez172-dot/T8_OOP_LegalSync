package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseFileData;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Document;
import ec.edu.espe.legalsync.model.Evidence;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import ec.edu.espe.legalsync.utils.ConsoleInputValidator;
import ec.edu.espe.legalsync.utils.InputValidator;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import javax.swing.BorderFactory;
import javax.swing.GroupLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * NetBeans JFrame Form covering judicial case registration and classification
 * ({@code ACTIVE}/{@code PASSIVE} states) plus the multi-criteria search
 * engine and complete dossier/debt inspector.
 *
 * @author CodeLex Team, ESPE
 */
public class FrmCases extends javax.swing.JFrame {

    private static final long serialVersionUID = 1L;

    private final FrmLegalSync parentMenu;
    private final GuiStorageSession storageSession;
    private final LegalSyncService service;
    private DefaultTableModel allCasesModel;
    private DefaultTableModel searchResultsModel;
    private List<Client> indexedClients = new ArrayList<>();
    private List<Lawyer> indexedLawyers = new ArrayList<>();
    private List<Lawyer> selectedLawyers = new ArrayList<>();
    private JTextField txtSelectedLawyers;
    private JButton btnSelectLawyers;
    private JButton btnDeleteCase;
    private JPanel pnlLawyerSelector;
    private CaseFile currentDossierCase = null;
    private boolean canWrite = false;
    private boolean canExport = false;
    private boolean formDirty = false;
    private boolean suppressDirtyTracking = false;

    public FrmCases() {
        this(null, new GuiStorageSession(), 0);
    }

    public FrmCases(FrmLegalSync parentMenu, GuiStorageSession storageSession, int initialTab) {
        SwingTheme.installLookAndFeel();
        this.parentMenu = parentMenu;
        this.storageSession = storageSession;
        this.service = storageSession.getService();
        initComponents();
        configureForm(initialTab);
        refreshAllData();
    }

    private void configureForm(int initialTab) {
        setupMultiLawyerSelector();
        setupCaseDeleteAction();
        if (parentMenu != null) {
            parentMenu.installSecondaryNavigationBar(this, this::confirmCanLeave);
        }
        SwingTheme.applyExecutiveDarkTheme(this);
        SwingTheme.applyWindowIcon(this);

        SwingTheme.stylePrimaryButton(btnRegisterCase);
        SwingTheme.stylePrimaryButton(btnExportDossierPdf);
        SwingTheme.styleSecondaryButton(btnSelectLawyers);
        SwingTheme.styleSecondaryButton(btnSearchCases);
        SwingTheme.styleSecondaryButton(btnBackToMenu);
        SwingTheme.styleSecondaryButton(btnUpdateStatus);
        SwingTheme.styleSecondaryButton(btnClearCaseForm);
        SwingTheme.styleDangerButton(btnDeleteCase);
        SwingTheme.styleSecondaryButton(btnInspectFromList);
        SwingTheme.styleSecondaryButton(btnExportCasePdf);
        SwingTheme.styleSecondaryButton(btnPickOpeningDate);
        SwingTheme.styleSecondaryButton(btnResetSearch);
        SwingTheme.styleSecondaryButton(btnCloseDossier);
        lblHeaderTitle.setForeground(SwingTheme.TEXT_PRIMARY);
        lblDossierTitle.setForeground(SwingTheme.GOLD_ACCENT);

        txtSearchCaseId.setToolTipText("Filtrar por código de juicio o ID interno");

        SwingTheme.updateConnectionBadge(
                lblConnectionBadge,
                storageSession.isCloudConnected(),
                storageSession.getConnectionBadgeText(),
                storageSession.getStatusDetail()
        );

        cmbCategory.removeAllItems();
        cmbSearchCategory.removeAllItems();
        cmbSearchCategory.addItem("Todas las categorías");
        for (LegalCategory cat : LegalCategory.values()) {
            cmbCategory.addItem(cat.getDisplayName());
            cmbSearchCategory.addItem(cat.getDisplayName());
        }

        cmbPriority.removeAllItems();
        for (Priority prio : Priority.values()) {
            cmbPriority.addItem(prio.getDisplayName());
        }

        cmbStatus.removeAllItems();
        cmbSearchStatus.removeAllItems();
        cmbSearchStatus.addItem("Todos los estados");
        for (CaseStatus st : CaseStatus.values()) {
            cmbStatus.addItem(st.getDisplayName());
            cmbSearchStatus.addItem(st.getDisplayName());
        }

        allCasesModel = SwingTheme.createNonEditableTableModel(
                "Apertura", "Juicio", "Título", "Cliente", "Demandado",
                "Categoría", "Estado", "Prioridad", "Clase", "Unidad Judicial", "Abogados", "ID"
        );
        tblAllCases.setModel(allCasesModel);
        SwingTheme.styleTable(tblAllCases);
        SwingTheme.configureColumnWidths(
                tblAllCases,
                new int[]{95, 135, 180, 155, 145, 105, 105, 85, 110, 145, 190, 0},
                0
        );
        SwingTheme.hideColumnInView(tblAllCases, 11);

        searchResultsModel = SwingTheme.createNonEditableTableModel(
                "Juicio", "Título", "Cliente", "Categoría", "Estado",
                "Prioridad", "Deuda Pendiente", "Estado de Cuenta", "ID"
        );
        tblSearchResults.setModel(searchResultsModel);
        SwingTheme.styleTable(tblSearchResults);
        SwingTheme.configureColumnWidths(
                tblSearchResults,
                new int[]{140, 210, 175, 110, 105, 85, 130, 215, 0},
                0
        );
        SwingTheme.hideColumnInView(tblSearchResults, 8);

        pnlDossierPanel.setVisible(false);

        tblSearchResults.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int viewRow = tblSearchResults.getSelectedRow();
                if (viewRow >= 0) {
                    int modelRow = tblSearchResults.convertRowIndexToModel(viewRow);
                    int caseId = (Integer) tblSearchResults.getModel().getValueAt(modelRow, 8);
                    showCaseDossier(service.findCaseById(caseId));
                } else {
                    hideCaseDossier();
                }
            }
        });

        User current = service.getCurrentUser();
        this.canWrite = current != null && current.hasPermission(Permissible.PERMISSION_WRITE);
        this.canExport = current != null && current.hasPermission(Permissible.PERMISSION_EXPORT_REPORTS);
        btnRegisterCase.setEnabled(canWrite);
        btnSelectLawyers.setEnabled(canWrite);
        btnUpdateStatus.setEnabled(false);
        btnDeleteCase.setEnabled(false);
        btnInspectFromList.setEnabled(false);
        btnExportCasePdf.setEnabled(false);
        btnExportDossierPdf.setEnabled(false);
        SwingTheme.configureDatePickerField(txtOpeningDate, btnPickOpeningDate, canWrite);

        tblAllCases.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectedCaseIntoForm();
                syncCaseSelectionActions();
            }
        });

        resetRegistrationDefaults();
        tbdCases.setSelectedIndex(initialTab == 1 ? 1 : 0);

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
        }, txtDocketNumber, txtTitle, txtProcessClass, txtJudicialUnit, txtOpeningDate,
                txtDefIdNumber, txtDefName, txtDefContact, txtDefAddress);
    }

    private boolean confirmCanLeave() {
        return !formDirty || SwingTheme.confirmDiscardUnsavedChanges(this);
    }

    private void syncCaseSelectionActions() {
        boolean hasSelection = tblAllCases.getSelectedRow() >= 0;
        btnUpdateStatus.setEnabled(canWrite && hasSelection);
        btnDeleteCase.setEnabled(canWrite && hasSelection);
        btnInspectFromList.setEnabled(hasSelection);
        btnExportCasePdf.setEnabled(canExport && hasSelection);
    }

    private CaseFile getSelectedCaseFromAllCasesTable() {
        int viewRow = tblAllCases.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        int modelRow = tblAllCases.convertRowIndexToModel(viewRow);
        int caseId = (Integer) tblAllCases.getModel().getValueAt(modelRow, 11);
        return service.findCaseById(caseId);
    }

    private void loadSelectedCaseIntoForm() {
        CaseFile cf = getSelectedCaseFromAllCasesTable();
        if (cf == null) {
            return;
        }
        suppressDirtyTracking = true;
        try {
            txtCaseId.setText(String.valueOf(cf.getCaseId()));
            txtCaseId.setEditable(false);
            txtDocketNumber.setText(cf.getDocketNumber() != null ? cf.getDocketNumber() : "");
            txtTitle.setText(cf.getTitle() != null ? cf.getTitle() : "");
            txtProcessClass.setText(cf.getProcessClass() != null ? cf.getProcessClass() : "");
            if (cf.getCategory() != null) {
                cmbCategory.setSelectedIndex(cf.getCategory().ordinal());
            }
            if (cf.getPriority() != null) {
                cmbPriority.setSelectedIndex(cf.getPriority().ordinal());
            }
            if (cf.getStatus() != null) {
                cmbStatus.setSelectedIndex(cf.getStatus().ordinal());
            }
            txtJudicialUnit.setText(cf.getJudicialUnit() != null ? cf.getJudicialUnit() : "");
            txtOpeningDate.setText(cf.getOpeningDate() != null
                    ? cf.getOpeningDate().toString() : LocalDate.now().toString());

            if (cf.getClient() != null) {
                for (int i = 0; i < indexedClients.size(); i++) {
                    Client c = indexedClients.get(i);
                    if (c.getClientId() == cf.getClient().getClientId()
                            || (c.getIdNumber() != null && c.getIdNumber().equalsIgnoreCase(cf.getClient().getIdNumber()))) {
                        cmbClient.setSelectedIndex(i);
                        break;
                    }
                }
            }
            List<Lawyer> resolvedLawyers = new ArrayList<>();
            for (Lawyer assigned : cf.getAssignedLawyers()) {
                Lawyer matched = findIndexedLawyer(assigned);
                resolvedLawyers.add(matched != null ? matched : assigned);
            }
            selectedLawyers = resolvedLawyers;
            updateSelectedLawyersField();

            Defendant def = cf.getDefendant();
            if (def != null) {
                txtDefIdNumber.setText(def.getIdNumber() != null ? def.getIdNumber() : "");
                txtDefName.setText(def.getName() != null ? def.getName() : "");
                txtDefContact.setText(def.getContactInfo() != null ? def.getContactInfo() : "");
                txtDefAddress.setText(def.getAddress() != null ? def.getAddress() : "");
            } else {
                txtDefIdNumber.setText("");
                txtDefName.setText("");
                txtDefContact.setText("");
                txtDefAddress.setText("");
            }
            formDirty = false;
        } finally {
            suppressDirtyTracking = false;
        }
    }

    private void resetRegistrationDefaults() {
        suppressDirtyTracking = true;
        try {
            txtCaseId.setText(String.valueOf(service.getCaseService().generateNextCaseId()));
            txtCaseId.setEditable(canWrite);
            txtDocketNumber.setText("");
            txtTitle.setText("");
            txtProcessClass.setText("Procedimiento Sumario");
            txtJudicialUnit.setText("");
            txtOpeningDate.setText(LocalDate.now().toString());
            txtDefIdNumber.setText("");
            txtDefName.setText("");
            txtDefContact.setText("");
            txtDefAddress.setText("");
            selectedLawyers = new ArrayList<>();
            if (!indexedLawyers.isEmpty()) {
                selectedLawyers.add(indexedLawyers.get(0));
            }
            updateSelectedLawyersField();
            tblAllCases.clearSelection();
            syncCaseSelectionActions();
            formDirty = false;
        } finally {
            suppressDirtyTracking = false;
        }
    }

    private void refreshAllData() {
        indexedClients = new ArrayList<>(service.getClients());
        cmbClient.removeAllItems();
        for (Client c : indexedClients) {
            cmbClient.addItem(c.getName() + " — " + c.getIdNumber());
        }

        indexedLawyers = new ArrayList<>(service.getAuthenticationService().getLawyers());
        cmbLawyer.removeAllItems();
        for (Lawyer l : indexedLawyers) {
            cmbLawyer.addItem(l.getName() + " — " + l.getRole().getDisplayName() + " (" + l.getEmail() + ")");
        }
        syncSelectedLawyersWithIndex();
        updateSelectedLawyersField();

        allCasesModel.setRowCount(0);
        for (CaseFile cf : service.getCaseFiles()) {
            allCasesModel.addRow(new Object[]{
                cf.getOpeningDate(),
                cf.getDocketNumber(),
                cf.getTitle(),
                cf.getClient() != null ? cf.getClient().getName() : "N/A",
                cf.getDefendant() != null ? cf.getDefendant().getName() : "N/A",
                cf.getCategory() != null ? cf.getCategory().getDisplayName() : "N/A",
                cf.getStatus() != null ? cf.getStatus().getDisplayName() : "N/A",
                cf.getPriority() != null ? cf.getPriority().getDisplayName() : "N/A",
                cf.getProcessClass(),
                cf.getJudicialUnit(),
                cf.getAssignedLawyersDisplay(),
                cf.getCaseId()
            });
        }
        syncCaseSelectionActions();
        applyMultiCriteriaSearch();
    }

    private void setupCaseDeleteAction() {
        btnDeleteCase = new JButton("Eliminar Expediente");
        btnDeleteCase.setToolTipText("Eliminar el expediente seleccionado");
        btnDeleteCase.addActionListener(e -> deleteSelectedCase());

        JPanel wrapper = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)) {
            @Override
            public int getBaseline(int width, int height) {
                return btnClearCaseForm.getBaseline(width, height);
            }
        };
        wrapper.setOpaque(false);
        if (pnlCaseForm.getLayout() instanceof GroupLayout groupLayout) {
            groupLayout.replace(btnClearCaseForm, wrapper);
        }
        wrapper.add(btnClearCaseForm);
        wrapper.add(btnDeleteCase);
    }

    private void deleteSelectedCase() {
        CaseFile target = getSelectedCaseFromAllCasesTable();
        if (target == null) {
            SwingTheme.showValidationWarning(this,
                    "Seleccione un expediente en la tabla inferior para eliminarlo.");
            return;
        }
        if (!SwingTheme.confirm(this, "Eliminar Expediente",
                "¿Está seguro de eliminar el expediente #" + target.getCaseId()
                + " (" + target.getDocketNumber() + ")?\nEsta acción no se puede deshacer.")) {
            return;
        }
        try {
            service.deleteCase(target.getCaseId());
            refreshAllData();
            resetRegistrationDefaults();
            SwingTheme.showInfo(this, "Expediente eliminado",
                    "Expediente " + target.getDocketNumber() + " eliminado correctamente.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }

    private void setupMultiLawyerSelector() {
        lblLawyer.setText("Abogados asignados:");
        txtSelectedLawyers = new JTextField();
        txtSelectedLawyers.setEditable(false);
        txtSelectedLawyers.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        txtSelectedLawyers.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (canWrite) {
                    openLawyerSelectionDialog();
                }
            }
        });

        btnSelectLawyers = new JButton("Seleccionar...");
        btnSelectLawyers.setToolTipText("Elegir uno o varios abogados responsables del expediente");
        btnSelectLawyers.addActionListener(e -> openLawyerSelectionDialog());

        pnlLawyerSelector = new JPanel(new BorderLayout(6, 0)) {
            @Override
            public int getBaseline(int width, int height) {
                return txtSelectedLawyers.getBaseline(width, height);
            }
        };
        pnlLawyerSelector.setOpaque(false);
        pnlLawyerSelector.add(txtSelectedLawyers, BorderLayout.CENTER);
        pnlLawyerSelector.add(btnSelectLawyers, BorderLayout.EAST);

        if (pnlCaseForm.getLayout() instanceof GroupLayout groupLayout) {
            groupLayout.replace(cmbLawyer, pnlLawyerSelector);
        }
    }

    private void openLawyerSelectionDialog() {
        if (indexedLawyers.isEmpty()) {
            SwingTheme.showValidationWarning(this,
                    "No existen abogados activos registrados para asignar al expediente.");
            return;
        }

        JDialog dialog = new JDialog(this, "Seleccionar Abogados Asignados", true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(SwingTheme.BG_MAIN);
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        JLabel lblHint = new JLabel("Marque uno o varios abogados activos (el primero será el abogado titular):");
        lblHint.setForeground(SwingTheme.TEXT_PRIMARY);
        lblHint.setFont(SwingTheme.FONT_BOLD);
        root.add(lblHint, BorderLayout.NORTH);

        JPanel checkPanel = new JPanel(new GridLayout(0, 1, 4, 6));
        checkPanel.setBackground(SwingTheme.BG_CARD);
        checkPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        List<JCheckBox> checkBoxes = new ArrayList<>();
        for (Lawyer lawyer : indexedLawyers) {
            String label = lawyer.getName() + " — " + lawyer.getRole().getDisplayName()
                    + " (" + lawyer.getEmail() + ")";
            JCheckBox cb = new JCheckBox(label, isLawyerInSelection(lawyer, selectedLawyers));
            cb.setOpaque(false);
            cb.setForeground(SwingTheme.TEXT_PRIMARY);
            cb.setFont(SwingTheme.FONT_BODY);
            cb.setFocusPainted(false);
            checkBoxes.add(cb);
            checkPanel.add(cb);
        }

        JScrollPane scrollPane = new JScrollPane(checkPanel);
        scrollPane.setBorder(BorderFactory.createLineBorder(SwingTheme.BORDER_SUBTLE, 1));
        scrollPane.getViewport().setBackground(SwingTheme.BG_CARD);
        scrollPane.setPreferredSize(new Dimension(460, Math.min(260, Math.max(120, indexedLawyers.size() * 34))));
        root.add(scrollPane, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton btnCancel = new JButton("Cancelar");
        JButton btnAccept = new JButton("Aceptar");
        actions.add(btnCancel);
        actions.add(btnAccept);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        SwingTheme.applyWindowIcon(dialog);
        SwingTheme.styleSecondaryButton(btnCancel);
        SwingTheme.stylePrimaryButton(btnAccept);

        btnCancel.addActionListener(e -> dialog.dispose());
        btnAccept.addActionListener(e -> {
            List<Lawyer> chosen = new ArrayList<>();
            for (int i = 0; i < checkBoxes.size(); i++) {
                if (checkBoxes.get(i).isSelected()) {
                    chosen.add(indexedLawyers.get(i));
                }
            }
            if (chosen.isEmpty()) {
                SwingTheme.showValidationWarning(dialog,
                        "Debe seleccionar al menos un abogado asignado para el expediente.");
                return;
            }
            selectedLawyers = chosen;
            updateSelectedLawyersField();
            dialog.dispose();
        });

        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void syncSelectedLawyersWithIndex() {
        List<Lawyer> refreshed = new ArrayList<>();
        for (Lawyer current : selectedLawyers) {
            Lawyer matched = findIndexedLawyer(current);
            if (matched != null && !isLawyerInSelection(matched, refreshed)) {
                refreshed.add(matched);
            }
        }
        if (refreshed.isEmpty() && !indexedLawyers.isEmpty()) {
            refreshed.add(indexedLawyers.get(0));
        }
        selectedLawyers = refreshed;
    }

    private Lawyer findIndexedLawyer(Lawyer target) {
        if (target == null) {
            return null;
        }
        for (Lawyer candidate : indexedLawyers) {
            if (isSameLawyerIdentity(candidate, target)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isLawyerInSelection(Lawyer target, List<Lawyer> list) {
        for (Lawyer item : list) {
            if (isSameLawyerIdentity(item, target)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSameLawyerIdentity(Lawyer first, Lawyer second) {
        if (first == second) {
            return true;
        }
        if (first == null || second == null) {
            return false;
        }
        if (first.getUserId() > 0 && second.getUserId() > 0 && first.getUserId() == second.getUserId()) {
            return true;
        }
        return first.getEmail() != null && second.getEmail() != null
                && !first.getEmail().trim().isEmpty()
                && first.getEmail().trim().equalsIgnoreCase(second.getEmail().trim());
    }

    private void updateSelectedLawyersField() {
        if (txtSelectedLawyers == null) {
            return;
        }
        if (selectedLawyers.isEmpty()) {
            txtSelectedLawyers.setText("Sin abogados seleccionados");
            txtSelectedLawyers.setToolTipText("Haga clic en Seleccionar... para asignar uno o varios abogados");
            return;
        }
        StringJoiner names = new StringJoiner(", ");
        StringBuilder tooltip = new StringBuilder("<html>Abogados asignados:<br>");
        for (int i = 0; i < selectedLawyers.size(); i++) {
            Lawyer l = selectedLawyers.get(i);
            names.add(l.getName());
            tooltip.append(i == 0 ? "• [Titular] " : "• ")
                    .append(l.getName())
                    .append(" (").append(l.getEmail()).append(")<br>");
        }
        tooltip.append("</html>");
        txtSelectedLawyers.setText(names.toString());
        txtSelectedLawyers.setToolTipText(tooltip.toString());

        Lawyer primary = selectedLawyers.get(0);
        for (int i = 0; i < indexedLawyers.size(); i++) {
            if (isSameLawyerIdentity(indexedLawyers.get(i), primary)) {
                cmbLawyer.setSelectedIndex(i);
                break;
            }
        }
    }

    private void applyMultiCriteriaSearch() {
        List<CaseFile> allCases = service.getCaseFiles();
        String docketOrIdQuery = txtSearchCaseId.getText().trim();
        String clientQuery = txtSearchClient.getText().trim();
        int catIdx = cmbSearchCategory.getSelectedIndex();
        LegalCategory cat = (catIdx > 0) ? LegalCategory.values()[catIdx - 1] : null;
        int stIdx = cmbSearchStatus.getSelectedIndex();
        CaseStatus st = (stIdx > 0) ? CaseStatus.values()[stIdx - 1] : null;

        List<CaseFile> baseFiltered = service.getSearchEngine()
                .searchMultiCriteria(allCases, null, clientQuery, cat, st);

        if (docketOrIdQuery.isEmpty()) {
            populateSearchTable(baseFiltered);
            return;
        }

        String lowerQuery = docketOrIdQuery.toLowerCase(Locale.ROOT);
        List<CaseFile> filtered = new ArrayList<>();
        for (CaseFile cf : baseFiltered) {
            boolean matchesDocket = cf.getDocketNumber() != null
                    && cf.getDocketNumber().toLowerCase(Locale.ROOT).contains(lowerQuery);
            boolean matchesId = String.valueOf(cf.getCaseId()).equals(docketOrIdQuery);
            if (matchesDocket || matchesId) {
                filtered.add(cf);
            }
        }
        populateSearchTable(filtered);
    }

    private void populateSearchTable(List<CaseFile> cases) {
        searchResultsModel.setRowCount(0);
        for (CaseFile cf : cases) {
            searchResultsModel.addRow(new Object[]{
                cf.getDocketNumber(),
                cf.getTitle(),
                cf.getClient() != null ? cf.getClient().getName() : "N/A",
                cf.getCategory() != null ? cf.getCategory().getDisplayName() : "N/A",
                cf.getStatus() != null ? cf.getStatus().getDisplayName() : "N/A",
                cf.getPriority() != null ? cf.getPriority().getDisplayName() : "N/A",
                SwingTheme.formatCurrency(cf.calculateTotalDebt()),
                cf.isPaidInFull() ? "PAGADO EN SU TOTALIDAD" : "PENDIENTE",
                cf.getCaseId()
            });
        }
        tblSearchResults.clearSelection();
        hideCaseDossier();
    }

    private void showCaseDossier(CaseFile cf) {
        if (cf == null) {
            hideCaseDossier();
            return;
        }
        currentDossierCase = cf;
        btnExportDossierPdf.setEnabled(canExport);
        renderDossierSummary(cf);
        pnlDossierPanel.setVisible(true);
        pnlSearchTab.revalidate();
        pnlSearchTab.repaint();
    }

    private void hideCaseDossier() {
        currentDossierCase = null;
        btnExportDossierPdf.setEnabled(false);
        pnlDossierPanel.setVisible(false);
        txtDossierDetail.setText("");
        pnlSearchTab.revalidate();
        pnlSearchTab.repaint();
    }

    private void exportCaseDossierPdf(CaseFile targetCase) {
        if (targetCase == null) {
            SwingTheme.showValidationWarning(this, "Seleccione un expediente válido para exportar su ficha en PDF.");
            return;
        }
        try {
            String rawCode = (targetCase.getDocketNumber() != null && !targetCase.getDocketNumber().trim().isEmpty())
                    ? targetCase.getDocketNumber().trim()
                    : String.valueOf(targetCase.getCaseId());
            String safeCode = rawCode.replaceAll("[^A-Za-z0-9._-]", "_");
            String defaultName = "LegalSync_Expediente_" + safeCode + ".pdf";

            Path pdfPath = ExportDialogs.chooseSavePdfFile(
                    this, "Exportar Ficha Integral del Expediente en PDF", defaultName);
            if (pdfPath == null) {
                return;
            }

            Path savedPdf = service.getReportService().exportCaseDossierPdf(targetCase, pdfPath);
            ExportDialogs.showExportSuccessDialog(this, savedPdf);
        } catch (LegalSyncException ex) {
            SwingTheme.showFileExportError(this, ex);
        } catch (Exception ex) {
            SwingTheme.showFileExportError(this, ex);
        }
    }

    private void renderDossierSummary(CaseFile cf) {
        if (cf == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("==================================================\n");
        sb.append(" FICHA INTEGRAL DEL EXPEDIENTE #").append(cf.getCaseId()).append("\n");
        sb.append("==================================================\n");
        sb.append("Juicio         : ").append(cf.getDocketNumber()).append("\n");
        sb.append("Título         : ").append(cf.getTitle()).append("\n");
        sb.append("Proceso        : ").append(cf.getProcessClass()).append("\n");
        sb.append("Categoría      : ").append(cf.getCategory() != null ? cf.getCategory().getDisplayName() : "N/A").append("\n");
        sb.append("Prioridad      : ").append(cf.getPriority() != null ? cf.getPriority().getDisplayName() : "N/A").append("\n");
        sb.append("Estado         : ").append(cf.getStatus() != null ? cf.getStatus().getDisplayName() : "N/A").append("\n");
        sb.append("Unidad Judicial: ").append(cf.getJudicialUnit()).append("\n");
        sb.append("Fecha Apertura : ").append(cf.getOpeningDate()).append("\n\n");

        Client cl = cf.getClient();
        if (cl != null) {
            sb.append("--- PERFIL DEL CLIENTE ---\n");
            sb.append("Nombre    : ").append(cl.getName()).append("\n");
            sb.append("Cédula/RUC: ").append(cl.getIdNumber()).append("\n");
            sb.append("Contacto  : ").append(cl.getPhone()).append(" | ").append(cl.getEmail()).append("\n");
            sb.append("Dirección : ").append(cl.getAddress()).append("\n\n");
        }

        Defendant def = cf.getDefendant();
        if (def != null) {
            sb.append("--- CONTRAPARTE (DEMANDADO) ---\n");
            sb.append("Nombre    : ").append(def.getName()).append(" (").append(def.getIdNumber()).append(")\n");
            sb.append("Contacto  : ").append(def.getContactInfo()).append("\n\n");
        }

        List<Lawyer> lawyers = cf.getAssignedLawyers();
        sb.append("--- ABOGADOS ASIGNADOS (").append(lawyers.size()).append(") ---\n");
        if (lawyers.isEmpty()) {
            sb.append(" • Sin abogados asignados\n\n");
        } else {
            for (int i = 0; i < lawyers.size(); i++) {
                Lawyer law = lawyers.get(i);
                sb.append(i == 0 ? " • [Titular] " : " • ")
                        .append(law.getName())
                        .append(" (").append(law.getEmail()).append(")\n");
            }
            sb.append("\n");
        }

        sb.append("--- ESTADO FINANCIERO Y DEUDA ---\n");
        sb.append("Total Facturado: ").append(SwingTheme.formatCurrency(cf.calculateTotalBilled())).append("\n");
        sb.append("Total Pagado   : ").append(SwingTheme.formatCurrency(cf.calculateTotalPaid())).append("\n");
        sb.append("Deuda Pendiente: ").append(SwingTheme.formatCurrency(cf.calculateTotalDebt())).append("\n");
        sb.append("Cuenta         : ").append(cf.isPaidInFull() ? "PAGADO EN SU TOTALIDAD" : "PENDIENTE").append("\n\n");

        sb.append("--- GASTOS REGISTRADOS (").append(cf.getExpenses().size()).append(") ---\n");
        for (Expense ex : cf.getExpenses()) {
            sb.append(" • #").append(ex.getExpenseId()).append(" [").append(ex.getExpenseDate()).append("] ")
                    .append(ex.getDescription()).append(" -> ").append(SwingTheme.formatCurrency(ex.getAmount()))
                    .append(" (").append(ex.isPaid() ? "PAGADO" : "PENDIENTE").append(")\n");
        }

        sb.append("\n--- DILIGENCIAS Y AUDIENCIAS (").append(cf.getDeadlines().size()).append(") ---\n");
        for (Deadline dl : cf.getDeadlines()) {
            sb.append(" • #").append(dl.getDeadlineId()).append(" [").append(dl.getTargetDate()).append("] ")
                    .append(dl.getDescription()).append(" (").append(dl.isCompleted() ? "COMPLETADA" : "PENDIENTE").append(")\n");
        }

        sb.append("\n--- DOCUMENTOS (").append(cf.getDocuments().size())
                .append(") Y EVIDENCIAS (").append(cf.getEvidences().size()).append(") ---\n");
        for (Document doc : cf.getDocuments()) {
            sb.append(" [DOC] ").append(doc.getName()).append(" -> ").append(doc.getFilePath()).append("\n");
        }
        for (Evidence ev : cf.getEvidences()) {
            sb.append(" [EVI] ").append(ev.getType()).append(": ").append(ev.getDescription())
                    .append(" -> ").append(ev.getFilePath()).append("\n");
        }

        txtDossierDetail.setText(sb.toString());
        txtDossierDetail.setCaretPosition(0);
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
     * Prepares the Case Management tab in clean creation mode and focuses the
     * judicial docket code input.
     */
    public void openForCaseCreation() {
        if (tbdCases.getTabCount() > 0) {
            tbdCases.setSelectedIndex(0);
        }
        resetRegistrationDefaults();
        SwingUtilities.invokeLater(() -> txtDocketNumber.requestFocusInWindow());
    }

    /**
     * Switches to the Multi-Criteria Search tab with cleared filters and focuses
     * the docket/case filter field.
     */
    public void openForMultiCriteriaSearch() {
        if (tbdCases.getTabCount() > 1) {
            tbdCases.setSelectedIndex(1);
        }
        txtSearchCaseId.setText("");
        txtSearchClient.setText("");
        if (cmbSearchCategory.getItemCount() > 0) {
            cmbSearchCategory.setSelectedIndex(0);
        }
        if (cmbSearchStatus.getItemCount() > 0) {
            cmbSearchStatus.setSelectedIndex(0);
        }
        applyMultiCriteriaSearch();
        SwingUtilities.invokeLater(() -> txtSearchCaseId.requestFocusInWindow());
    }

    /**
     * Switches to the Search &amp; Consultation tab and prompts the user to select
     * which case dossier to inspect when multiple cases exist.
     */
    public void openForDossierInspection() {
        if (tbdCases.getTabCount() > 1) {
            tbdCases.setSelectedIndex(1);
        }
        applyMultiCriteriaSearch();
        SwingUtilities.invokeLater(() -> {
            if (!isShowing()) {
                return;
            }
            Integer chosenRow = promptSelectCaseIndex(
                    "Consultar Dossier del Expediente",
                    "Seleccione el expediente cuya ficha integral desea consultar:");
            if (chosenRow != null && chosenRow >= 0 && chosenRow < tblSearchResults.getRowCount()) {
                tblSearchResults.setRowSelectionInterval(chosenRow, chosenRow);
                int modelRow = tblSearchResults.convertRowIndexToModel(chosenRow);
                int caseId = (Integer) tblSearchResults.getModel().getValueAt(modelRow, 8);
                showCaseDossier(service.findCaseById(caseId));
            }
            tblSearchResults.requestFocusInWindow();
        });
    }

    /**
     * Switches to the Case Management tab, prompts the user to choose the
     * target case when multiple cases exist, loads it into the form, and opens
     * the multi-lawyer selection dialog when permitted by RBAC.
     */
    public void openForLawyerAssignment() {
        if (tbdCases.getTabCount() > 0) {
            tbdCases.setSelectedIndex(0);
        }
        SwingUtilities.invokeLater(() -> {
            if (!isShowing()) {
                return;
            }
            Integer chosenRow = promptSelectCaseIndex(
                    "Asignar Abogados a Expediente",
                    "Seleccione el expediente al que desea asignar abogados:");
            if (chosenRow != null && chosenRow >= 0 && chosenRow < tblAllCases.getRowCount()) {
                tblAllCases.setRowSelectionInterval(chosenRow, chosenRow);
                loadSelectedCaseIntoForm();
                syncCaseSelectionActions();
                if (btnSelectLawyers != null) {
                    btnSelectLawyers.requestFocusInWindow();
                }
                if (canWrite && !indexedLawyers.isEmpty()) {
                    openLawyerSelectionDialog();
                }
            }
        });
    }

    private Integer promptSelectCaseIndex(String title, String message) {
        List<CaseFile> cases = service.getCaseFiles();
        if (cases.isEmpty()) {
            SwingTheme.showInfo(this, title, "No hay expedientes registrados actualmente.");
            return null;
        }
        if (cases.size() == 1) {
            return 0;
        }
        String[] choices = new String[cases.size()];
        for (int i = 0; i < cases.size(); i++) {
            CaseFile cf = cases.get(i);
            String docket = cf.getDocketNumber() != null ? cf.getDocketNumber() : ("#" + cf.getCaseId());
            String caseTitle = cf.getTitle() != null ? cf.getTitle() : "";
            choices[i] = docket + " — " + caseTitle;
        }
        Object selected = JOptionPane.showInputDialog(
                this,
                message,
                title,
                JOptionPane.QUESTION_MESSAGE,
                null,
                choices,
                choices[0]
        );
        if (selected == null) {
            return null;
        }
        for (int i = 0; i < choices.length; i++) {
            if (choices[i].equals(selected)) {
                return i;
            }
        }
        return null;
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
        tbdCases = new javax.swing.JTabbedPane();
        pnlRegisterTab = new javax.swing.JPanel();
        pnlCaseForm = new javax.swing.JPanel();
        lblCaseId = new javax.swing.JLabel();
        txtCaseId = new javax.swing.JTextField();
        lblDocket = new javax.swing.JLabel();
        txtDocketNumber = new javax.swing.JTextField();
        lblTitle = new javax.swing.JLabel();
        txtTitle = new javax.swing.JTextField();
        lblProcessClass = new javax.swing.JLabel();
        txtProcessClass = new javax.swing.JTextField();
        lblCategory = new javax.swing.JLabel();
        cmbCategory = new javax.swing.JComboBox<>();
        lblPriority = new javax.swing.JLabel();
        cmbPriority = new javax.swing.JComboBox<>();
        lblStatus = new javax.swing.JLabel();
        cmbStatus = new javax.swing.JComboBox<>();
        lblJudicialUnit = new javax.swing.JLabel();
        txtJudicialUnit = new javax.swing.JTextField();
        lblClient = new javax.swing.JLabel();
        cmbClient = new javax.swing.JComboBox<>();
        lblLawyer = new javax.swing.JLabel();
        cmbLawyer = new javax.swing.JComboBox<>();
        lblDefIdNum = new javax.swing.JLabel();
        txtDefIdNumber = new javax.swing.JTextField();
        lblDefName = new javax.swing.JLabel();
        txtDefName = new javax.swing.JTextField();
        lblDefContact = new javax.swing.JLabel();
        txtDefContact = new javax.swing.JTextField();
        lblOpeningDate = new javax.swing.JLabel();
        txtOpeningDate = new javax.swing.JTextField();
        btnPickOpeningDate = new javax.swing.JButton();
        lblDefAddress = new javax.swing.JLabel();
        txtDefAddress = new javax.swing.JTextField();
        btnRegisterCase = new javax.swing.JButton();
        btnUpdateStatus = new javax.swing.JButton();
        btnInspectFromList = new javax.swing.JButton();
        btnExportCasePdf = new javax.swing.JButton();
        btnClearCaseForm = new javax.swing.JButton();
        scrAllCases = new javax.swing.JScrollPane();
        tblAllCases = new javax.swing.JTable();
        pnlSearchTab = new javax.swing.JPanel();
        pnlSearchBar = new javax.swing.JPanel();
        lblFilterId = new javax.swing.JLabel();
        txtSearchCaseId = new javax.swing.JTextField();
        lblFilterClient = new javax.swing.JLabel();
        txtSearchClient = new javax.swing.JTextField();
        lblFilterCat = new javax.swing.JLabel();
        cmbSearchCategory = new javax.swing.JComboBox<>();
        lblFilterStatus = new javax.swing.JLabel();
        cmbSearchStatus = new javax.swing.JComboBox<>();
        btnSearchCases = new javax.swing.JButton();
        btnResetSearch = new javax.swing.JButton();
        scrSearchResults = new javax.swing.JScrollPane();
        tblSearchResults = new javax.swing.JTable();
        pnlDossierPanel = new javax.swing.JPanel();
        lblDossierTitle = new javax.swing.JLabel();
        btnExportDossierPdf = new javax.swing.JButton();
        btnCloseDossier = new javax.swing.JButton();
        scrDossierDetail = new javax.swing.JScrollPane();
        txtDossierDetail = new javax.swing.JTextArea();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("LegalSync — Expedientes");
        setMinimumSize(new java.awt.Dimension(1120, 680));

        pnlHeader.setBackground(new java.awt.Color(35, 35, 35));

        lblHeaderTitle.setFont(new java.awt.Font("SansSerif", 1, 18)); // NOI18N
        lblHeaderTitle.setForeground(new java.awt.Color(237, 237, 237));
        lblHeaderTitle.setText("Expedientes Judiciales");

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
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 430, Short.MAX_VALUE)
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

        pnlRegisterTab.setBackground(new java.awt.Color(28, 28, 30));

        pnlCaseForm.setBackground(new java.awt.Color(38, 38, 41));
        pnlCaseForm.setBorder(javax.swing.BorderFactory.createTitledBorder("Datos del Expediente"));

        lblCaseId.setText("ID del caso:");

        lblDocket.setText("Código de juicio:");

        lblTitle.setText("Título expediente:");

        lblProcessClass.setText("Clase de proceso:");

        lblCategory.setText("Categoría legal:");

        lblPriority.setText("Prioridad:");

        lblStatus.setText("Estado procesal:");

        lblJudicialUnit.setText("Unidad Judicial:");

        lblClient.setText("Cliente:");

        lblLawyer.setText("Abogado asignado:");

        lblDefIdNum.setText("Cédula demandado:");

        lblDefName.setText("Nombre demandado:");

        lblDefContact.setText("Contacto demand.:");

        lblOpeningDate.setText("Apertura:");

        btnPickOpeningDate.setText("Elegir");
        btnPickOpeningDate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnPickOpeningDateActionPerformed(evt);
            }
        });

        lblDefAddress.setText("Dir. demand.:");

        btnRegisterCase.setText("Crear Expediente");
        btnRegisterCase.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRegisterCaseActionPerformed(evt);
            }
        });

        btnUpdateStatus.setText("Actualizar Expediente");
        btnUpdateStatus.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnUpdateStatusActionPerformed(evt);
            }
        });

        btnInspectFromList.setText("Ver Ficha");
        btnInspectFromList.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnInspectFromListActionPerformed(evt);
            }
        });

        btnExportCasePdf.setText("Exportar PDF");
        btnExportCasePdf.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnExportCasePdfActionPerformed(evt);
            }
        });

        btnClearCaseForm.setText("Limpiar");
        btnClearCaseForm.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnClearCaseFormActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlCaseFormLayout = new javax.swing.GroupLayout(pnlCaseForm);
        pnlCaseForm.setLayout(pnlCaseFormLayout);
        pnlCaseFormLayout.setHorizontalGroup(
            pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCaseFormLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(pnlCaseFormLayout.createSequentialGroup()
                        .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblCaseId, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblTitle, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblCategory, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblStatus, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblClient, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblDefIdNum, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblDefContact, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(8, 8, 8)
                        .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(txtCaseId, javax.swing.GroupLayout.DEFAULT_SIZE, 320, Short.MAX_VALUE)
                            .addComponent(txtTitle, javax.swing.GroupLayout.DEFAULT_SIZE, 320, Short.MAX_VALUE)
                            .addComponent(cmbCategory, 0, 320, Short.MAX_VALUE)
                            .addComponent(cmbStatus, 0, 320, Short.MAX_VALUE)
                            .addComponent(cmbClient, 0, 320, Short.MAX_VALUE)
                            .addComponent(txtDefIdNumber, javax.swing.GroupLayout.DEFAULT_SIZE, 320, Short.MAX_VALUE)
                            .addComponent(txtDefContact, javax.swing.GroupLayout.DEFAULT_SIZE, 320, Short.MAX_VALUE))
                        .addGap(18, 18, 18)
                        .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblDocket, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblProcessClass, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblPriority, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblJudicialUnit, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblLawyer, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblDefName, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblOpeningDate, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(8, 8, 8)
                        .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(txtDocketNumber, javax.swing.GroupLayout.DEFAULT_SIZE, 340, Short.MAX_VALUE)
                            .addComponent(txtProcessClass, javax.swing.GroupLayout.DEFAULT_SIZE, 340, Short.MAX_VALUE)
                            .addComponent(cmbPriority, 0, 340, Short.MAX_VALUE)
                            .addComponent(txtJudicialUnit, javax.swing.GroupLayout.DEFAULT_SIZE, 340, Short.MAX_VALUE)
                            .addComponent(cmbLawyer, 0, 340, Short.MAX_VALUE)
                            .addComponent(txtDefName, javax.swing.GroupLayout.DEFAULT_SIZE, 340, Short.MAX_VALUE)
                            .addGroup(pnlCaseFormLayout.createSequentialGroup()
                                .addComponent(txtOpeningDate, javax.swing.GroupLayout.PREFERRED_SIZE, 100, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(6, 6, 6)
                                .addComponent(btnPickOpeningDate)
                                .addGap(10, 10, 10)
                                .addComponent(lblDefAddress)
                                .addGap(6, 6, 6)
                                .addComponent(txtDefAddress, javax.swing.GroupLayout.DEFAULT_SIZE, 110, Short.MAX_VALUE))))
                    .addGroup(pnlCaseFormLayout.createSequentialGroup()
                        .addComponent(btnRegisterCase)
                        .addGap(10, 10, 10)
                        .addComponent(btnUpdateStatus)
                        .addGap(10, 10, 10)
                        .addComponent(btnInspectFromList)
                        .addGap(10, 10, 10)
                        .addComponent(btnExportCasePdf)
                        .addGap(10, 10, 10)
                        .addComponent(btnClearCaseForm)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 60, Short.MAX_VALUE)))
                .addGap(12, 12, 12))
        );
        pnlCaseFormLayout.setVerticalGroup(
            pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCaseFormLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblCaseId)
                    .addComponent(txtCaseId, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblDocket)
                    .addComponent(txtDocketNumber, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(6, 6, 6)
                .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblTitle)
                    .addComponent(txtTitle, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblProcessClass)
                    .addComponent(txtProcessClass, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(6, 6, 6)
                .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblCategory)
                    .addComponent(cmbCategory, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblPriority)
                    .addComponent(cmbPriority, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(6, 6, 6)
                .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblStatus)
                    .addComponent(cmbStatus, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblJudicialUnit)
                    .addComponent(txtJudicialUnit, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(6, 6, 6)
                .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblClient)
                    .addComponent(cmbClient, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblLawyer)
                    .addComponent(cmbLawyer, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(6, 6, 6)
                .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblDefIdNum)
                    .addComponent(txtDefIdNumber, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblDefName)
                    .addComponent(txtDefName, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(6, 6, 6)
                .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblDefContact)
                    .addComponent(txtDefContact, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblOpeningDate)
                    .addComponent(txtOpeningDate, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnPickOpeningDate)
                    .addComponent(lblDefAddress)
                    .addComponent(txtDefAddress, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(10, 10, 10)
                .addGroup(pnlCaseFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnRegisterCase)
                    .addComponent(btnUpdateStatus)
                    .addComponent(btnInspectFromList)
                    .addComponent(btnExportCasePdf)
                    .addComponent(btnClearCaseForm))
                .addGap(6, 6, 6))
        );

        tblAllCases.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tblAllCasesMouseClicked(evt);
            }
        });
        scrAllCases.setViewportView(tblAllCases);

        javax.swing.GroupLayout pnlRegisterTabLayout = new javax.swing.GroupLayout(pnlRegisterTab);
        pnlRegisterTab.setLayout(pnlRegisterTabLayout);
        pnlRegisterTabLayout.setHorizontalGroup(
            pnlRegisterTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlRegisterTabLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addGroup(pnlRegisterTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlCaseForm, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(scrAllCases))
                .addGap(10, 10, 10))
        );
        pnlRegisterTabLayout.setVerticalGroup(
            pnlRegisterTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlRegisterTabLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addComponent(pnlCaseForm, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(8, 8, 8)
                .addComponent(scrAllCases, javax.swing.GroupLayout.DEFAULT_SIZE, 210, Short.MAX_VALUE)
                .addGap(8, 8, 8))
        );

        tbdCases.addTab("Gestión de Expedientes", pnlRegisterTab);

        pnlSearchTab.setBackground(new java.awt.Color(28, 28, 30));

        pnlSearchBar.setBackground(new java.awt.Color(38, 38, 41));
        pnlSearchBar.setBorder(javax.swing.BorderFactory.createTitledBorder("Filtros de Búsqueda"));

        lblFilterId.setText("Juicio:");

        lblFilterClient.setText("Cliente:");

        lblFilterCat.setText("Categoría:");

        lblFilterStatus.setText("Estado:");

        btnSearchCases.setText("Buscar");
        btnSearchCases.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnSearchCasesActionPerformed(evt);
            }
        });

        btnResetSearch.setText("Todos");
        btnResetSearch.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnResetSearchActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlSearchBarLayout = new javax.swing.GroupLayout(pnlSearchBar);
        pnlSearchBar.setLayout(pnlSearchBarLayout);
        pnlSearchBarLayout.setHorizontalGroup(
            pnlSearchBarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlSearchBarLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addComponent(lblFilterId)
                .addGap(6, 6, 6)
                .addComponent(txtSearchCaseId, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(lblFilterClient)
                .addGap(6, 6, 6)
                .addComponent(txtSearchClient, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(lblFilterCat)
                .addGap(6, 6, 6)
                .addComponent(cmbSearchCategory, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(lblFilterStatus)
                .addGap(6, 6, 6)
                .addComponent(cmbSearchStatus, javax.swing.GroupLayout.PREFERRED_SIZE, 150, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(btnSearchCases)
                .addGap(8, 8, 8)
                .addComponent(btnResetSearch)
                .addContainerGap(12, Short.MAX_VALUE))
        );
        pnlSearchBarLayout.setVerticalGroup(
            pnlSearchBarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlSearchBarLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addGroup(pnlSearchBarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblFilterId)
                    .addComponent(txtSearchCaseId, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblFilterClient)
                    .addComponent(txtSearchClient, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblFilterCat)
                    .addComponent(cmbSearchCategory, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblFilterStatus)
                    .addComponent(cmbSearchStatus, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnSearchCases)
                    .addComponent(btnResetSearch))
                .addGap(8, 8, 8))
        );

        tblSearchResults.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tblSearchResultsMouseClicked(evt);
            }
        });
        scrSearchResults.setViewportView(tblSearchResults);

        pnlDossierPanel.setBackground(new java.awt.Color(38, 38, 41));
        pnlDossierPanel.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(56, 56, 61)));

        lblDossierTitle.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        lblDossierTitle.setForeground(new java.awt.Color(214, 188, 110));
        lblDossierTitle.setText("Ficha Integral");

        btnExportDossierPdf.setText("Exportar PDF");
        btnExportDossierPdf.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnExportDossierPdfActionPerformed(evt);
            }
        });

        btnCloseDossier.setText("Cerrar ficha");
        btnCloseDossier.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCloseDossierActionPerformed(evt);
            }
        });

        txtDossierDetail.setEditable(false);
        txtDossierDetail.setColumns(30);
        txtDossierDetail.setFont(new java.awt.Font("Monospaced", 0, 12)); // NOI18N
        txtDossierDetail.setLineWrap(true);
        txtDossierDetail.setRows(16);
        txtDossierDetail.setWrapStyleWord(true);
        scrDossierDetail.setViewportView(txtDossierDetail);

        javax.swing.GroupLayout pnlDossierPanelLayout = new javax.swing.GroupLayout(pnlDossierPanel);
        pnlDossierPanel.setLayout(pnlDossierPanelLayout);
        pnlDossierPanelLayout.setHorizontalGroup(
            pnlDossierPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlDossierPanelLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addComponent(lblDossierTitle)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 40, Short.MAX_VALUE)
                .addComponent(btnExportDossierPdf)
                .addGap(6, 6, 6)
                .addComponent(btnCloseDossier)
                .addGap(10, 10, 10))
            .addComponent(scrDossierDetail, javax.swing.GroupLayout.DEFAULT_SIZE, 408, Short.MAX_VALUE)
        );
        pnlDossierPanelLayout.setVerticalGroup(
            pnlDossierPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlDossierPanelLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(pnlDossierPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(lblDossierTitle)
                    .addComponent(btnExportDossierPdf)
                    .addComponent(btnCloseDossier))
                .addGap(6, 6, 6)
                .addComponent(scrDossierDetail, javax.swing.GroupLayout.DEFAULT_SIZE, 402, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout pnlSearchTabLayout = new javax.swing.GroupLayout(pnlSearchTab);
        pnlSearchTab.setLayout(pnlSearchTabLayout);
        pnlSearchTabLayout.setHorizontalGroup(
            pnlSearchTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlSearchTabLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addGroup(pnlSearchTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlSearchBar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(pnlSearchTabLayout.createSequentialGroup()
                        .addComponent(scrSearchResults, javax.swing.GroupLayout.DEFAULT_SIZE, 630, Short.MAX_VALUE)
                        .addGap(10, 10, 10)
                        .addComponent(pnlDossierPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 410, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(10, 10, 10))
        );
        pnlSearchTabLayout.setVerticalGroup(
            pnlSearchTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlSearchTabLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addComponent(pnlSearchBar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addGroup(pnlSearchTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(scrSearchResults, javax.swing.GroupLayout.DEFAULT_SIZE, 440, Short.MAX_VALUE)
                    .addComponent(pnlDossierPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(10, 10, 10))
        );

        tbdCases.addTab("Consulta y Búsqueda", pnlSearchTab);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(pnlHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(tbdCases)
                .addGap(14, 14, 14))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(pnlHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(tbdCases)
                .addGap(14, 14, 14))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void btnBackToMenuActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBackToMenuActionPerformed
        returnToMenu();
    }//GEN-LAST:event_btnBackToMenuActionPerformed

    private void tblAllCasesMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tblAllCasesMouseClicked
        loadSelectedCaseIntoForm();
        syncCaseSelectionActions();
    }//GEN-LAST:event_tblAllCasesMouseClicked

    private void btnRegisterCaseActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRegisterCaseActionPerformed
        if (indexedClients.isEmpty()) {
            SwingTheme.showValidationWarning(this,
                    "No existen clientes registrados. Registre primero un cliente en el módulo Clientes y Demandados.");
            return;
        }
        int caseId;
        try {
            caseId = Integer.parseInt(txtCaseId.getText().trim());
            if (caseId <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            SwingTheme.showValidationWarning(this, "El ID del caso debe ser un número entero positivo.");
            return;
        }

        int clientIdx = cmbClient.getSelectedIndex();
        if (clientIdx < 0 || clientIdx >= indexedClients.size() || selectedLawyers.isEmpty()) {
            SwingTheme.showValidationWarning(this, "Seleccione un cliente y al menos un abogado asignado válidos.");
            return;
        }

        try {
            LocalDate openDate = ConsoleInputValidator.parseDateStrict(txtOpeningDate.getText().trim());
            Defendant def = service.getClientService().createValidatedDefendant(
                    caseId,
                    txtDefIdNumber.getText().trim(),
                    txtDefName.getText().trim(),
                    txtDefContact.getText().trim(),
                    txtDefAddress.getText().trim()
            );

            LegalCategory category = LegalCategory.values()[cmbCategory.getSelectedIndex()];
            Priority priority = Priority.values()[cmbPriority.getSelectedIndex()];
            CaseStatus status = CaseStatus.values()[cmbStatus.getSelectedIndex()];

            CaseFileData payload = new CaseFileData(
                    txtDocketNumber.getText().trim(),
                    txtTitle.getText().trim(),
                    txtProcessClass.getText().trim(),
                    category,
                    priority,
                    status,
                    txtJudicialUnit.getText().trim(),
                    openDate,
                    indexedClients.get(clientIdx),
                    new ArrayList<>(selectedLawyers),
                    def
            );
            CaseFile created = service.getCaseService().registerCaseFile(caseId, payload);
            refreshAllData();
            resetRegistrationDefaults();
            SwingTheme.showInfo(this, "Expediente registrado",
                    "Expediente #" + created.getCaseId() + " (" + created.getDocketNumber() + ") guardado correctamente.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnRegisterCaseActionPerformed

    private void btnUpdateStatusActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnUpdateStatusActionPerformed
        int viewRow = tblAllCases.getSelectedRow();
        if (viewRow < 0) {
            SwingTheme.showValidationWarning(this,
                    "Seleccione un expediente en la tabla inferior para actualizar sus datos.");
            return;
        }
        int clientIdx = cmbClient.getSelectedIndex();
        if (clientIdx < 0 || clientIdx >= indexedClients.size() || selectedLawyers.isEmpty()) {
            SwingTheme.showValidationWarning(this, "Seleccione un cliente y al menos un abogado asignado válidos.");
            return;
        }
        int modelRow = tblAllCases.convertRowIndexToModel(viewRow);
        int caseId = (Integer) tblAllCases.getModel().getValueAt(modelRow, 11);

        try {
            LocalDate openDate = ConsoleInputValidator.parseDateStrict(txtOpeningDate.getText().trim());
            LegalCategory category = LegalCategory.values()[cmbCategory.getSelectedIndex()];
            Priority priority = Priority.values()[cmbPriority.getSelectedIndex()];
            CaseStatus status = CaseStatus.values()[cmbStatus.getSelectedIndex()];
            CaseFile existing = service.findCaseById(caseId);
            int defId = (existing != null && existing.getDefendant() != null
                    && existing.getDefendant().getDefendantId() > 0)
                    ? existing.getDefendant().getDefendantId() : caseId;
            Defendant updatedDefendant = new Defendant(
                    defId,
                    InputValidator.validateEcuadorianIdNumber(txtDefIdNumber.getText().trim()),
                    InputValidator.validateSafeText(txtDefName.getText().trim(), "Nombre del demandado", 120, true),
                    InputValidator.validateSafeText(txtDefContact.getText().trim(), "Teléfono / Contacto", 120, false),
                    InputValidator.validateSafeText(txtDefAddress.getText().trim(),
                            "Dirección del demandado", InputValidator.MAX_ADDRESS_LENGTH, false)
            );

            CaseFileData payload = new CaseFileData(
                    txtDocketNumber.getText().trim(),
                    txtTitle.getText().trim(),
                    txtProcessClass.getText().trim(),
                    category,
                    priority,
                    status,
                    txtJudicialUnit.getText().trim(),
                    openDate,
                    indexedClients.get(clientIdx),
                    new ArrayList<>(selectedLawyers),
                    updatedDefendant
            );
            CaseFile updated = service.getCaseService().updateCase(caseId, payload);
            refreshAllData();
            resetRegistrationDefaults();
            SwingTheme.showInfo(this, "Expediente actualizado",
                    "Expediente " + updated.getDocketNumber() + " actualizado correctamente.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnUpdateStatusActionPerformed

    private void btnInspectFromListActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnInspectFromListActionPerformed
        CaseFile cf = getSelectedCaseFromAllCasesTable();
        if (cf == null) {
            SwingTheme.showValidationWarning(this, "Seleccione un expediente en la tabla para abrir su ficha.");
            return;
        }
        String queryText = (cf.getDocketNumber() != null && !cf.getDocketNumber().trim().isEmpty())
                ? cf.getDocketNumber()
                : String.valueOf(cf.getCaseId());
        txtSearchCaseId.setText(queryText);
        tbdCases.setSelectedIndex(1);
        applyMultiCriteriaSearch();
        for (int viewIdx = 0; viewIdx < tblSearchResults.getRowCount(); viewIdx++) {
            int mRow = tblSearchResults.convertRowIndexToModel(viewIdx);
            int rowCaseId = (Integer) tblSearchResults.getModel().getValueAt(mRow, 8);
            if (rowCaseId == cf.getCaseId()) {
                tblSearchResults.setRowSelectionInterval(viewIdx, viewIdx);
                showCaseDossier(cf);
                return;
            }
        }
        showCaseDossier(cf);
    }//GEN-LAST:event_btnInspectFromListActionPerformed

    private void btnExportCasePdfActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnExportCasePdfActionPerformed
        exportCaseDossierPdf(getSelectedCaseFromAllCasesTable());
    }//GEN-LAST:event_btnExportCasePdfActionPerformed

    private void btnExportDossierPdfActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnExportDossierPdfActionPerformed
        exportCaseDossierPdf(currentDossierCase);
    }//GEN-LAST:event_btnExportDossierPdfActionPerformed

    private void btnPickOpeningDateActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnPickOpeningDateActionPerformed
        if (canWrite && txtOpeningDate.isEnabled()) {
            SwingTheme.showDatePicker(btnPickOpeningDate, txtOpeningDate);
        }
    }//GEN-LAST:event_btnPickOpeningDateActionPerformed

    private void btnCloseDossierActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCloseDossierActionPerformed
        tblSearchResults.clearSelection();
        hideCaseDossier();
    }//GEN-LAST:event_btnCloseDossierActionPerformed

    private void btnClearCaseFormActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnClearCaseFormActionPerformed
        resetRegistrationDefaults();
    }//GEN-LAST:event_btnClearCaseFormActionPerformed

    private void btnSearchCasesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnSearchCasesActionPerformed
        applyMultiCriteriaSearch();
    }//GEN-LAST:event_btnSearchCasesActionPerformed

    private void btnResetSearchActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnResetSearchActionPerformed
        txtSearchCaseId.setText("");
        txtSearchClient.setText("");
        cmbSearchCategory.setSelectedIndex(0);
        cmbSearchStatus.setSelectedIndex(0);
        applyMultiCriteriaSearch();
    }//GEN-LAST:event_btnResetSearchActionPerformed

    private void tblSearchResultsMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tblSearchResultsMouseClicked
        int viewRow = tblSearchResults.getSelectedRow();
        if (viewRow >= 0) {
            int modelRow = tblSearchResults.convertRowIndexToModel(viewRow);
            int caseId = (Integer) tblSearchResults.getModel().getValueAt(modelRow, 8);
            showCaseDossier(service.findCaseById(caseId));
        }
    }//GEN-LAST:event_tblSearchResultsMouseClicked

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnBackToMenu;
    private javax.swing.JButton btnClearCaseForm;
    private javax.swing.JButton btnCloseDossier;
    private javax.swing.JButton btnExportCasePdf;
    private javax.swing.JButton btnExportDossierPdf;
    private javax.swing.JButton btnInspectFromList;
    private javax.swing.JButton btnPickOpeningDate;
    private javax.swing.JButton btnRegisterCase;
    private javax.swing.JButton btnResetSearch;
    private javax.swing.JButton btnSearchCases;
    private javax.swing.JButton btnUpdateStatus;
    private javax.swing.JComboBox<String> cmbCategory;
    private javax.swing.JComboBox<String> cmbClient;
    private javax.swing.JComboBox<String> cmbLawyer;
    private javax.swing.JComboBox<String> cmbPriority;
    private javax.swing.JComboBox<String> cmbSearchCategory;
    private javax.swing.JComboBox<String> cmbSearchStatus;
    private javax.swing.JComboBox<String> cmbStatus;
    private javax.swing.JLabel lblCaseId;
    private javax.swing.JLabel lblCategory;
    private javax.swing.JLabel lblClient;
    private javax.swing.JLabel lblConnectionBadge;
    private javax.swing.JLabel lblDefAddress;
    private javax.swing.JLabel lblDefContact;
    private javax.swing.JLabel lblDefIdNum;
    private javax.swing.JLabel lblDefName;
    private javax.swing.JLabel lblDocket;
    private javax.swing.JLabel lblDossierTitle;
    private javax.swing.JLabel lblFilterCat;
    private javax.swing.JLabel lblFilterClient;
    private javax.swing.JLabel lblFilterId;
    private javax.swing.JLabel lblFilterStatus;
    private javax.swing.JLabel lblHeaderTitle;
    private javax.swing.JLabel lblJudicialUnit;
    private javax.swing.JLabel lblLawyer;
    private javax.swing.JLabel lblOpeningDate;
    private javax.swing.JLabel lblPriority;
    private javax.swing.JLabel lblProcessClass;
    private javax.swing.JLabel lblStatus;
    private javax.swing.JLabel lblTitle;
    private javax.swing.JPanel pnlCaseForm;
    private javax.swing.JPanel pnlDossierPanel;
    private javax.swing.JPanel pnlHeader;
    private javax.swing.JPanel pnlRegisterTab;
    private javax.swing.JPanel pnlSearchBar;
    private javax.swing.JPanel pnlSearchTab;
    private javax.swing.JScrollPane scrAllCases;
    private javax.swing.JScrollPane scrDossierDetail;
    private javax.swing.JScrollPane scrSearchResults;
    private javax.swing.JTabbedPane tbdCases;
    private javax.swing.JTable tblAllCases;
    private javax.swing.JTable tblSearchResults;
    private javax.swing.JTextField txtCaseId;
    private javax.swing.JTextField txtDefAddress;
    private javax.swing.JTextField txtDefContact;
    private javax.swing.JTextField txtDefIdNumber;
    private javax.swing.JTextField txtDefName;
    private javax.swing.JTextField txtDocketNumber;
    private javax.swing.JTextArea txtDossierDetail;
    private javax.swing.JTextField txtJudicialUnit;
    private javax.swing.JTextField txtOpeningDate;
    private javax.swing.JTextField txtProcessClass;
    private javax.swing.JTextField txtSearchCaseId;
    private javax.swing.JTextField txtSearchClient;
    private javax.swing.JTextField txtTitle;
    // End of variables declaration//GEN-END:variables
}
