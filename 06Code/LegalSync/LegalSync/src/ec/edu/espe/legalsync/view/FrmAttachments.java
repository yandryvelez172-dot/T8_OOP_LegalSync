package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.Document;
import ec.edu.espe.legalsync.model.Evidence;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import ec.edu.espe.legalsync.utils.ConsoleInputValidator;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.GroupLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.table.DefaultTableModel;

/**
 * NetBeans JFrame Form managing legal documents and procedural evidences linked
 * to case files, with clean dark inputs, selection-aware file opening, and
 * role-based access controls.
 *
 * @author CodeLex Team, ESPE
 */
public class FrmAttachments extends javax.swing.JFrame {

    private static final long serialVersionUID = 1L;

    private final FrmLegalSync parentMenu;
    private final GuiStorageSession storageSession;
    private final LegalSyncService service;
    private DefaultTableModel documentsModel;
    private DefaultTableModel evidencesModel;
    private List<CaseFile> indexedCases = new ArrayList<>();
    private boolean updatingCombo = false;
    private JButton btnDeleteAttachment;
    private boolean formDirty = false;
    private boolean suppressDirtyTracking = false;

    public FrmAttachments() {
        this(null, new GuiStorageSession());
    }

    public FrmAttachments(FrmLegalSync parentMenu, GuiStorageSession storageSession) {
        SwingTheme.installLookAndFeel();
        this.parentMenu = parentMenu;
        this.storageSession = storageSession;
        this.service = storageSession.getService();
        initComponents();
        configureForm();
        refreshAllData();
    }

    private void configureForm() {
        setupAttachmentDeleteAction();
        if (parentMenu != null) {
            parentMenu.installSecondaryNavigationBar(this, this::confirmCanLeave);
        }
        SwingTheme.applyExecutiveDarkTheme(this);
        SwingTheme.applyWindowIcon(this);

        SwingTheme.stylePrimaryButton(btnAttach);
        SwingTheme.styleSecondaryButton(btnBrowseFile);
        SwingTheme.styleSecondaryButton(btnBackToMenu);
        SwingTheme.styleSecondaryButton(btnVerifyOpenFile);
        SwingTheme.styleSecondaryButton(btnClearForm);
        SwingTheme.styleDangerButton(btnDeleteAttachment);
        lblHeaderTitle.setForeground(SwingTheme.TEXT_PRIMARY);
        btnBrowseFile.setToolTipText("Explorar carpetas para elegir un archivo");

        txtDate.setText(LocalDate.now().toString());

        SwingTheme.updateConnectionBadge(
                lblConnectionBadge,
                storageSession.isCloudConnected(),
                storageSession.getConnectionBadgeText(),
                storageSession.getStatusDetail()
        );

        documentsModel = SwingTheme.createNonEditableTableModel(
                "Fecha", "Nombre del Documento", "Formato",
                "Ruta del Archivo", "ID"
        );
        tblDocuments.setModel(documentsModel);
        SwingTheme.styleTable(tblDocuments);
        SwingTheme.configureColumnWidths(
                tblDocuments, new int[]{105, 250, 100, 460, 55}, 1
        );

        evidencesModel = SwingTheme.createNonEditableTableModel(
                "Fecha", "Tipo", "Descripción",
                "Ruta del Archivo", "ID"
        );
        tblEvidences.setModel(evidencesModel);
        SwingTheme.styleTable(tblEvidences);
        SwingTheme.configureColumnWidths(
                tblEvidences, new int[]{105, 135, 260, 415, 55}, 1
        );

        btnVerifyOpenFile.setEnabled(false);
        btnDeleteAttachment.setEnabled(false);

        tblDocuments.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                if (tblDocuments.getSelectedRow() >= 0) {
                    tblEvidences.clearSelection();
                }
                syncOpenButtonState();
            }
        });
        tblEvidences.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                if (tblEvidences.getSelectedRow() >= 0) {
                    tblDocuments.clearSelection();
                }
                syncOpenButtonState();
            }
        });

        applyAttachmentKindSelection();
        applyVisualRbac();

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
        }, txtFilePath, txtPrimaryText, txtDate);
    }

    private boolean confirmCanLeave() {
        return !formDirty || SwingTheme.confirmDiscardUnsavedChanges(this);
    }

    private void setupAttachmentDeleteAction() {
        btnDeleteAttachment = new JButton("Eliminar Adjunto");
        btnDeleteAttachment.setToolTipText("Eliminar el documento o evidencia seleccionada");
        btnDeleteAttachment.addActionListener(e -> deleteSelectedAttachment());

        JPanel wrapper = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)) {
            @Override
            public int getBaseline(int width, int height) {
                return btnClearForm.getBaseline(width, height);
            }
        };
        wrapper.setOpaque(false);
        if (pnlAttachmentForm.getLayout() instanceof GroupLayout groupLayout) {
            groupLayout.replace(btnClearForm, wrapper);
        }
        wrapper.add(btnClearForm);
        wrapper.add(btnDeleteAttachment);
    }

    private void deleteSelectedAttachment() {
        CaseFile selectedCase = getSelectedCase();
        if (selectedCase == null) {
            SwingTheme.showValidationWarning(this, "Seleccione un expediente.");
            return;
        }
        int docRow = tblDocuments.getSelectedRow();
        int evRow = tblEvidences.getSelectedRow();
        if (docRow < 0 && evRow < 0) {
            SwingTheme.showValidationWarning(this,
                    "Seleccione un documento o una evidencia en las tablas inferiores para eliminar.");
            return;
        }
        try {
            if (docRow >= 0) {
                int modelRow = tblDocuments.convertRowIndexToModel(docRow);
                int docId = (Integer) documentsModel.getValueAt(modelRow, 4);
                String docName = String.valueOf(documentsModel.getValueAt(modelRow, 1));
                if (!SwingTheme.confirm(this, "Eliminar Documento",
                        "¿Desea eliminar el documento '" + docName + "' del expediente?")) {
                    return;
                }
                service.deleteDocument(selectedCase.getCaseId(), docId);
                refreshAllData();
                SwingTheme.showInfo(this, "Documento eliminado",
                        "Documento '" + docName + "' desvinculado del expediente.");
            } else {
                int modelRow = tblEvidences.convertRowIndexToModel(evRow);
                int evId = (Integer) evidencesModel.getValueAt(modelRow, 4);
                String evDesc = String.valueOf(evidencesModel.getValueAt(modelRow, 2));
                if (!SwingTheme.confirm(this, "Eliminar Evidencia",
                        "¿Desea eliminar la evidencia '" + evDesc + "' del expediente?")) {
                    return;
                }
                service.deleteEvidence(selectedCase.getCaseId(), evId);
                refreshAllData();
                SwingTheme.showInfo(this, "Evidencia eliminada",
                        "Evidencia '" + evDesc + "' desvinculada del expediente.");
            }
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }

    private void syncOpenButtonState() {
        boolean hasSelection = tblDocuments.getSelectedRow() >= 0 || tblEvidences.getSelectedRow() >= 0;
        btnVerifyOpenFile.setEnabled(hasSelection);
        User user = service.getCurrentUser();
        boolean canWrite = user != null && user.hasPermission(Permissible.PERMISSION_WRITE);
        btnDeleteAttachment.setEnabled(canWrite && hasSelection);
    }

    private void applyVisualRbac() {
        User user = service.getCurrentUser();
        boolean canWrite = user != null && user.hasPermission(Permissible.PERMISSION_WRITE);

        cmbAttachmentKind.setEnabled(canWrite);
        txtFilePath.setEnabled(canWrite);
        btnBrowseFile.setEnabled(canWrite);
        txtPrimaryText.setEnabled(canWrite);
        cmbFormatType.setEnabled(canWrite);
        txtDate.setEnabled(canWrite);
        btnAttach.setEnabled(canWrite);
        btnClearForm.setEnabled(canWrite);

        if (!canWrite) {
            String msg = "Modo solo lectura: su rol solo permite consultar y abrir archivos vinculados.";
            btnAttach.setToolTipText(msg);
            btnBrowseFile.setToolTipText(msg);
        }
    }

    private boolean isDocumentMode() {
        return cmbAttachmentKind.getSelectedIndex() != 1;
    }

    private void applyAttachmentKindSelection() {
        cmbFormatType.removeAllItems();
        if (isDocumentMode()) {
            lblPrimaryText.setText("Nombre del documento:");
            lblFormatType.setText("Formato:");
            lblDate.setText("Fecha (AAAA-MM-DD):");
            cmbFormatType.addItem("PDF");
            cmbFormatType.addItem("DOCX");
            cmbFormatType.addItem("XLSX");
            cmbFormatType.addItem("TXT");
        } else {
            lblPrimaryText.setText("Descripción evidencia:");
            lblFormatType.setText("Tipo evidencia:");
            lblDate.setText("Fecha (AAAA-MM-DD):");
            cmbFormatType.addItem("DOCUMENTAL");
            cmbFormatType.addItem("FOTOGRAFÍA");
            cmbFormatType.addItem("AUDIO");
            cmbFormatType.addItem("VIDEO");
            cmbFormatType.addItem("PERITAJE DIGITAL");
        }
    }

    private CaseFile getSelectedCase() {
        int idx = cmbCase.getSelectedIndex();
        return (idx >= 0 && idx < indexedCases.size()) ? indexedCases.get(idx) : null;
    }

    private void refreshAllData() {
        applyVisualRbac();
        CaseFile previous = getSelectedCase();
        Integer previousId = (previous != null) ? previous.getCaseId() : null;

        updatingCombo = true;
        indexedCases = new ArrayList<>(service.getCaseFiles());
        cmbCase.removeAllItems();
        int selectIdx = 0;
        for (int i = 0; i < indexedCases.size(); i++) {
            CaseFile cf = indexedCases.get(i);
            cmbCase.addItem(cf.getDocketNumber() + " — " + cf.getTitle());
            if (previousId != null && cf.getCaseId() == previousId) {
                selectIdx = i;
            }
        }
        if (!indexedCases.isEmpty()) {
            cmbCase.setSelectedIndex(selectIdx);
        }
        updatingCombo = false;

        populateCaseAttachments();
    }

    private void populateCaseAttachments() {
        documentsModel.setRowCount(0);
        evidencesModel.setRowCount(0);
        syncOpenButtonState();

        CaseFile selected = getSelectedCase();
        if (selected == null) {
            return;
        }
        CaseFile freshCase = service.findCaseById(selected.getCaseId());
        if (freshCase == null) {
            return;
        }

        for (Document doc : freshCase.getDocuments()) {
            documentsModel.addRow(new Object[]{
                doc.getUploadDate(),
                doc.getName(),
                doc.getType(),
                doc.getFilePath(),
                doc.getDocumentId()
            });
        }

        for (Evidence ev : freshCase.getEvidences()) {
            evidencesModel.addRow(new Object[]{
                ev.getCollectionDate(),
                ev.getType(),
                ev.getDescription(),
                ev.getFilePath(),
                ev.getEvidenceId()
            });
        }
    }

    private void clearAttachmentInputs() {
        suppressDirtyTracking = true;
        try {
            txtFilePath.setText("");
            txtPrimaryText.setText("");
            txtDate.setText(LocalDate.now().toString());
            if (cmbFormatType.getItemCount() > 0) {
                cmbFormatType.setSelectedIndex(0);
            }
            formDirty = false;
        } finally {
            suppressDirtyTracking = false;
        }
    }

    private void chooseLocalFile() {
        String dialogTitle = isDocumentMode()
                ? "Seleccionar documento legal"
                : "Seleccionar archivo de evidencia";
        Path currentSelection = null;
        String currentText = txtFilePath.getText().trim();
        if (!currentText.isEmpty()) {
            try {
                currentSelection = Path.of(currentText);
            } catch (Exception ignored) {
                currentSelection = null;
            }
        }

        Path selectedPath = ExportDialogs.chooseOpenFile(this, dialogTitle, currentSelection);
        if (selectedPath != null) {
            File selected = selectedPath.toFile();
            txtFilePath.setText(selected.getAbsolutePath());

            String fileName = selected.getName();
            if (txtPrimaryText.getText().trim().isEmpty()) {
                txtPrimaryText.setText(fileName);
            }

            int dotIdx = fileName.lastIndexOf('.');
            if (dotIdx > 0 && dotIdx < fileName.length() - 1) {
                String ext = fileName.substring(dotIdx + 1).toUpperCase(Locale.ROOT);
                if (isDocumentMode()) {
                    cmbFormatType.setSelectedItem(ext);
                } else {
                    if (ext.equals("JPG") || ext.equals("JPEG") || ext.equals("PNG")) {
                        cmbFormatType.setSelectedItem("FOTOGRAFÍA");
                    } else if (ext.equals("MP3") || ext.equals("WAV") || ext.equals("OGG")) {
                        cmbFormatType.setSelectedItem("AUDIO");
                    } else if (ext.equals("MP4") || ext.equals("AVI") || ext.equals("MOV")) {
                        cmbFormatType.setSelectedItem("VIDEO");
                    } else {
                        cmbFormatType.setSelectedItem("DOCUMENTAL");
                    }
                }
            }
        }
    }

    private void submitAttachment() {
        CaseFile selectedCase = getSelectedCase();
        if (selectedCase == null) {
            SwingTheme.showValidationWarning(this,
                    "Debe seleccionar un expediente antes de vincular archivos.");
            return;
        }

        String primaryText = txtPrimaryText.getText().trim();
        Object rawType = cmbFormatType.getEditor().getItem();
        String formatType = (rawType != null) ? rawType.toString().trim() : "";
        if (formatType.isEmpty() && cmbFormatType.getSelectedItem() != null) {
            formatType = cmbFormatType.getSelectedItem().toString().trim();
        }
        String filePath = txtFilePath.getText().trim();

        try {
            LocalDate parsedDate = ConsoleInputValidator.parseDateStrict(txtDate.getText().trim());
            int caseId = selectedCase.getCaseId();

            if (isDocumentMode()) {
                Document doc = service.getCaseService().attachDocument(
                        caseId, primaryText, formatType, filePath, parsedDate);
                clearAttachmentInputs();
                refreshAllData();
                SwingTheme.showInfo(this, "Documento vinculado",
                        "Documento '" + doc.getName() + "' vinculado correctamente al expediente.");
            } else {
                Evidence ev = service.getCaseService().attachEvidence(
                        caseId, primaryText, formatType, filePath, parsedDate);
                clearAttachmentInputs();
                refreshAllData();
                SwingTheme.showInfo(this, "Evidencia vinculada",
                        "Evidencia (" + ev.getType() + ") vinculada correctamente al expediente.");
            }
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }

    private void verifyOrOpenSelectedFile() {
        String selectedPath = null;
        int docRow = tblDocuments.getSelectedRow();
        int evRow = tblEvidences.getSelectedRow();

        if (docRow >= 0) {
            int modelRow = tblDocuments.convertRowIndexToModel(docRow);
            selectedPath = String.valueOf(documentsModel.getValueAt(modelRow, 3));
        } else if (evRow >= 0) {
            int modelRow = tblEvidences.convertRowIndexToModel(evRow);
            selectedPath = String.valueOf(evidencesModel.getValueAt(modelRow, 3));
        }

        if (selectedPath == null || selectedPath.trim().isEmpty()) {
            SwingTheme.showValidationWarning(this,
                    "Seleccione un documento o una evidencia en las tablas inferiores.");
            return;
        }

        try {
            Path path = Path.of(selectedPath.trim());
            if (!Files.exists(path)) {
                SwingTheme.showInfo(this, "Archivo no encontrado",
                        "Ruta registrada en el expediente:\n" + selectedPath
                        + "\n\nEl archivo no se encuentra actualmente en este equipo.");
                return;
            }
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                if (SwingTheme.confirm(this, "Abrir archivo",
                        "¿Desea abrir el archivo seleccionado?\n" + path.toAbsolutePath())) {
                    Desktop.getDesktop().open(new File(path.toUri()));
                }
            } else {
                SwingTheme.showInfo(this, "Archivo verificado",
                        "El archivo existe en:\n" + path.toAbsolutePath());
            }
        } catch (Exception ex) {
            SwingTheme.showValidationWarning(this,
                    "No se pudo abrir el archivo (" + selectedPath + "):\n" + ex.getMessage());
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
        pnlAttachmentForm = new javax.swing.JPanel();
        lblCase = new javax.swing.JLabel();
        cmbCase = new javax.swing.JComboBox<>();
        lblAttachmentKind = new javax.swing.JLabel();
        cmbAttachmentKind = new javax.swing.JComboBox<>();
        lblFilePath = new javax.swing.JLabel();
        txtFilePath = new javax.swing.JTextField();
        btnBrowseFile = new javax.swing.JButton();
        lblPrimaryText = new javax.swing.JLabel();
        txtPrimaryText = new javax.swing.JTextField();
        lblFormatType = new javax.swing.JLabel();
        cmbFormatType = new javax.swing.JComboBox<>();
        lblDate = new javax.swing.JLabel();
        txtDate = new javax.swing.JTextField();
        btnAttach = new javax.swing.JButton();
        btnVerifyOpenFile = new javax.swing.JButton();
        btnClearForm = new javax.swing.JButton();
        pnlDocumentsCard = new javax.swing.JPanel();
        scrDocuments = new javax.swing.JScrollPane();
        tblDocuments = new javax.swing.JTable();
        pnlEvidencesCard = new javax.swing.JPanel();
        scrEvidences = new javax.swing.JScrollPane();
        tblEvidences = new javax.swing.JTable();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("LegalSync — Documentos y Evidencias");
        setMinimumSize(new java.awt.Dimension(1060, 670));

        pnlHeader.setBackground(new java.awt.Color(35, 35, 35));

        lblHeaderTitle.setFont(new java.awt.Font("SansSerif", 1, 18)); // NOI18N
        lblHeaderTitle.setForeground(new java.awt.Color(237, 237, 237));
        lblHeaderTitle.setText("Documentos y Evidencias");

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

        pnlAttachmentForm.setBackground(new java.awt.Color(38, 38, 41));
        pnlAttachmentForm.setBorder(javax.swing.BorderFactory.createTitledBorder("Vincular Archivo al Expediente"));

        lblCase.setText("Expediente:");

        cmbCase.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmbCaseActionPerformed(evt);
            }
        });

        lblAttachmentKind.setText("Categoría:");

        cmbAttachmentKind.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Documento Legal", "Evidencia Procesal" }));
        cmbAttachmentKind.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmbAttachmentKindActionPerformed(evt);
            }
        });

        lblFilePath.setText("Archivo:");

        btnBrowseFile.setText("Examinar...");
        btnBrowseFile.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnBrowseFileActionPerformed(evt);
            }
        });

        lblPrimaryText.setText("Nombre del documento:");

        lblFormatType.setText("Formato:");

        cmbFormatType.setEditable(true);
        cmbFormatType.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "PDF", "DOCX", "XLSX", "TXT" }));

        lblDate.setText("Fecha (AAAA-MM-DD):");

        btnAttach.setText("Vincular Archivo");
        btnAttach.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnAttachActionPerformed(evt);
            }
        });

        btnVerifyOpenFile.setText("Abrir Archivo");
        btnVerifyOpenFile.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnVerifyOpenFileActionPerformed(evt);
            }
        });

        btnClearForm.setText("Limpiar");
        btnClearForm.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnClearFormActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlAttachmentFormLayout = new javax.swing.GroupLayout(pnlAttachmentForm);
        pnlAttachmentForm.setLayout(pnlAttachmentFormLayout);
        pnlAttachmentFormLayout.setHorizontalGroup(
            pnlAttachmentFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlAttachmentFormLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlAttachmentFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(pnlAttachmentFormLayout.createSequentialGroup()
                        .addComponent(lblCase, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(8, 8, 8)
                        .addComponent(cmbCase, 0, 450, Short.MAX_VALUE)
                        .addGap(18, 18, 18)
                        .addComponent(lblAttachmentKind)
                        .addGap(8, 8, 8)
                        .addComponent(cmbAttachmentKind, javax.swing.GroupLayout.PREFERRED_SIZE, 220, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(pnlAttachmentFormLayout.createSequentialGroup()
                        .addComponent(lblFilePath, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(8, 8, 8)
                        .addComponent(txtFilePath, javax.swing.GroupLayout.DEFAULT_SIZE, 710, Short.MAX_VALUE)
                        .addGap(10, 10, 10)
                        .addComponent(btnBrowseFile))
                    .addGroup(pnlAttachmentFormLayout.createSequentialGroup()
                        .addComponent(lblPrimaryText, javax.swing.GroupLayout.PREFERRED_SIZE, 155, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(8, 8, 8)
                        .addComponent(txtPrimaryText, javax.swing.GroupLayout.DEFAULT_SIZE, 270, Short.MAX_VALUE)
                        .addGap(14, 14, 14)
                        .addComponent(lblFormatType)
                        .addGap(8, 8, 8)
                        .addComponent(cmbFormatType, javax.swing.GroupLayout.PREFERRED_SIZE, 155, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(14, 14, 14)
                        .addComponent(lblDate)
                        .addGap(8, 8, 8)
                        .addComponent(txtDate, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(pnlAttachmentFormLayout.createSequentialGroup()
                        .addComponent(btnAttach)
                        .addGap(10, 10, 10)
                        .addComponent(btnVerifyOpenFile)
                        .addGap(10, 10, 10)
                        .addComponent(btnClearForm)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 400, Short.MAX_VALUE)))
                .addGap(12, 12, 12))
        );
        pnlAttachmentFormLayout.setVerticalGroup(
            pnlAttachmentFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlAttachmentFormLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(pnlAttachmentFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblCase)
                    .addComponent(cmbCase, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblAttachmentKind)
                    .addComponent(cmbAttachmentKind, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlAttachmentFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblFilePath)
                    .addComponent(txtFilePath, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnBrowseFile))
                .addGap(8, 8, 8)
                .addGroup(pnlAttachmentFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblPrimaryText)
                    .addComponent(txtPrimaryText, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblFormatType)
                    .addComponent(cmbFormatType, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblDate)
                    .addComponent(txtDate, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(10, 10, 10)
                .addGroup(pnlAttachmentFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnAttach)
                    .addComponent(btnVerifyOpenFile)
                    .addComponent(btnClearForm))
                .addGap(8, 8, 8))
        );

        pnlDocumentsCard.setBackground(new java.awt.Color(38, 38, 41));
        pnlDocumentsCard.setBorder(javax.swing.BorderFactory.createTitledBorder("Documentos del Expediente"));

        scrDocuments.setViewportView(tblDocuments);

        javax.swing.GroupLayout pnlDocumentsCardLayout = new javax.swing.GroupLayout(pnlDocumentsCard);
        pnlDocumentsCard.setLayout(pnlDocumentsCardLayout);
        pnlDocumentsCardLayout.setHorizontalGroup(
            pnlDocumentsCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlDocumentsCardLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addComponent(scrDocuments)
                .addGap(8, 8, 8))
        );
        pnlDocumentsCardLayout.setVerticalGroup(
            pnlDocumentsCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlDocumentsCardLayout.createSequentialGroup()
                .addGap(4, 4, 4)
                .addComponent(scrDocuments, javax.swing.GroupLayout.DEFAULT_SIZE, 155, Short.MAX_VALUE)
                .addGap(6, 6, 6))
        );

        pnlEvidencesCard.setBackground(new java.awt.Color(38, 38, 41));
        pnlEvidencesCard.setBorder(javax.swing.BorderFactory.createTitledBorder("Evidencias del Expediente"));

        scrEvidences.setViewportView(tblEvidences);

        javax.swing.GroupLayout pnlEvidencesCardLayout = new javax.swing.GroupLayout(pnlEvidencesCard);
        pnlEvidencesCard.setLayout(pnlEvidencesCardLayout);
        pnlEvidencesCardLayout.setHorizontalGroup(
            pnlEvidencesCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlEvidencesCardLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addComponent(scrEvidences)
                .addGap(8, 8, 8))
        );
        pnlEvidencesCardLayout.setVerticalGroup(
            pnlEvidencesCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlEvidencesCardLayout.createSequentialGroup()
                .addGap(4, 4, 4)
                .addComponent(scrEvidences, javax.swing.GroupLayout.DEFAULT_SIZE, 155, Short.MAX_VALUE)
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
                    .addComponent(pnlAttachmentForm, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(pnlDocumentsCard, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(pnlEvidencesCard, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(14, 14, 14))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(pnlHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(pnlAttachmentForm, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(8, 8, 8)
                .addComponent(pnlDocumentsCard, javax.swing.GroupLayout.DEFAULT_SIZE, 195, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(pnlEvidencesCard, javax.swing.GroupLayout.DEFAULT_SIZE, 195, Short.MAX_VALUE)
                .addGap(12, 12, 12))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void btnBackToMenuActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBackToMenuActionPerformed
        returnToMenu();
    }//GEN-LAST:event_btnBackToMenuActionPerformed

    private void cmbCaseActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmbCaseActionPerformed
        if (!updatingCombo) {
            populateCaseAttachments();
        }
    }//GEN-LAST:event_cmbCaseActionPerformed

    private void cmbAttachmentKindActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmbAttachmentKindActionPerformed
        applyAttachmentKindSelection();
    }//GEN-LAST:event_cmbAttachmentKindActionPerformed

    private void btnBrowseFileActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBrowseFileActionPerformed
        chooseLocalFile();
    }//GEN-LAST:event_btnBrowseFileActionPerformed

    private void btnAttachActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnAttachActionPerformed
        submitAttachment();
    }//GEN-LAST:event_btnAttachActionPerformed

    private void btnVerifyOpenFileActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnVerifyOpenFileActionPerformed
        verifyOrOpenSelectedFile();
    }//GEN-LAST:event_btnVerifyOpenFileActionPerformed

    private void btnClearFormActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnClearFormActionPerformed
        clearAttachmentInputs();
    }//GEN-LAST:event_btnClearFormActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnAttach;
    private javax.swing.JButton btnBackToMenu;
    private javax.swing.JButton btnBrowseFile;
    private javax.swing.JButton btnClearForm;
    private javax.swing.JButton btnVerifyOpenFile;
    private javax.swing.JComboBox<String> cmbAttachmentKind;
    private javax.swing.JComboBox<String> cmbCase;
    private javax.swing.JComboBox<String> cmbFormatType;
    private javax.swing.JLabel lblAttachmentKind;
    private javax.swing.JLabel lblCase;
    private javax.swing.JLabel lblConnectionBadge;
    private javax.swing.JLabel lblDate;
    private javax.swing.JLabel lblFilePath;
    private javax.swing.JLabel lblFormatType;
    private javax.swing.JLabel lblHeaderTitle;
    private javax.swing.JLabel lblPrimaryText;
    private javax.swing.JPanel pnlAttachmentForm;
    private javax.swing.JPanel pnlDocumentsCard;
    private javax.swing.JPanel pnlEvidencesCard;
    private javax.swing.JPanel pnlHeader;
    private javax.swing.JScrollPane scrDocuments;
    private javax.swing.JScrollPane scrEvidences;
    private javax.swing.JTable tblDocuments;
    private javax.swing.JTable tblEvidences;
    private javax.swing.JTextField txtDate;
    private javax.swing.JTextField txtFilePath;
    private javax.swing.JTextField txtPrimaryText;
    // End of variables declaration//GEN-END:variables
}
