package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.DeadlineType;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import ec.edu.espe.legalsync.utils.ConsoleInputValidator;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.GroupLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

/**
 * NetBeans JFrame Form managing procedural dispositions, upcoming deadlines,
 * and chronological hearing schedule with semantic state pills and
 * selection-gated actions.
 *
 * @author CodeLex Team, ESPE
 */
public class FrmSchedule extends javax.swing.JFrame {

    private static final long serialVersionUID = 1L;

    private final FrmLegalSync parentMenu;
    private final GuiStorageSession storageSession;
    private final LegalSyncService service;
    private DefaultTableModel scheduleModel;
    private List<CaseFile> indexedCases = new ArrayList<>();
    private Deadline selectedDeadline = null;
    private boolean canWrite = false;
    private JButton btnDeleteDeadline;
    private boolean formDirty = false;
    private boolean suppressDirtyTracking = false;

    public FrmSchedule() {
        this(null, new GuiStorageSession());
    }

    public FrmSchedule(FrmLegalSync parentMenu, GuiStorageSession storageSession) {
        SwingTheme.installLookAndFeel();
        this.parentMenu = parentMenu;
        this.storageSession = storageSession;
        this.service = storageSession.getService();
        initComponents();
        configureForm();
        refreshAllData();
    }

    private void configureForm() {
        setupScheduleDeleteAction();
        if (parentMenu != null) {
            parentMenu.installSecondaryNavigationBar(this, this::confirmCanLeave);
        }
        SwingTheme.applyExecutiveDarkTheme(this);
        SwingTheme.applyWindowIcon(this);

        SwingTheme.stylePrimaryButton(btnAddDeadline);
        SwingTheme.styleSecondaryButton(btnCompleteDeadline);
        SwingTheme.styleSecondaryButton(btnBackToMenu);
        SwingTheme.styleSecondaryButton(btnUpdateDeadline);
        SwingTheme.styleSecondaryButton(btnClearForm);
        SwingTheme.styleDangerButton(btnDeleteDeadline);
        SwingTheme.styleSecondaryButton(btnPickDate);
        lblHeaderTitle.setForeground(SwingTheme.TEXT_PRIMARY);

        cmbCase.setPrototypeDisplayValue("17203-2026-00000 — Expediente judicial");
        cmbDeadlineType.setPrototypeDisplayValue("Audiencia / Presentación");
        cmbAssignedUser.setPrototypeDisplayValue("abogado.responsable@legalsync.ec");
        cmbFilterState.setPrototypeDisplayValue("Todas las diligencias");

        SwingTheme.updateConnectionBadge(
                lblConnectionBadge,
                storageSession.isCloudConnected(),
                storageSession.getConnectionBadgeText(),
                storageSession.getStatusDetail()
        );

        cmbDeadlineType.removeAllItems();
        for (DeadlineType dt : DeadlineType.values()) {
            cmbDeadlineType.addItem(dt.getDisplayName());
        }

        cmbFilterState.removeAllItems();
        cmbFilterState.addItem("Todas las diligencias");
        cmbFilterState.addItem("Solo pendientes");
        cmbFilterState.addItem("Solo completadas");
        cmbFilterState.addItem("Solo vencidas");

        txtTargetDate.setText(LocalDate.now().plusDays(7).toString());

        scheduleModel = SwingTheme.createNonEditableTableModel(
                "Fecha Objetivo", "Plazo", "Juicio", "Tipo",
                "Audiencia / Diligencia", "Disposición", "Responsable", "Estado",
                "ID Caso", "ID"
        );
        tblSchedule.setModel(scheduleModel);
        SwingTheme.styleTable(tblSchedule);
        SwingTheme.configureColumnWidths(
                tblSchedule,
                new int[]{105, 120, 135, 100, 195, 180, 155, 140, 0, 0},
                0
        );
        TableColumn statusCol = tblSchedule.getColumnModel().getColumn(7);
        statusCol.setMinWidth(130);
        statusCol.setPreferredWidth(140);
        SwingTheme.hideColumnInView(tblSchedule, 8);
        SwingTheme.hideColumnInView(tblSchedule, 9);

        User current = service.getCurrentUser();
        boolean canIssue = current != null && current.hasPermission(Permissible.PERMISSION_ISSUE_DISPOSITIONS);
        this.canWrite = current != null && current.hasPermission(Permissible.PERMISSION_WRITE);
        boolean canPickDate = canIssue || canWrite;
        btnAddDeadline.setEnabled(canIssue);
        btnUpdateDeadline.setEnabled(false);
        btnCompleteDeadline.setEnabled(false);
        btnDeleteDeadline.setEnabled(false);
        SwingTheme.configureDatePickerField(txtTargetDate, btnPickDate, canPickDate);

        tblSchedule.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectedDeadlineFromTable();
                syncSelectionButtons();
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
        }, txtDescription, txtDisposition, txtTargetDate);
    }

    private boolean confirmCanLeave() {
        return !formDirty || SwingTheme.confirmDiscardUnsavedChanges(this);
    }

    private void setupScheduleDeleteAction() {
        btnDeleteDeadline = new JButton("Eliminar Evento");
        btnDeleteDeadline.setToolTipText("Eliminar la audiencia o tarea seleccionada");
        btnDeleteDeadline.addActionListener(e -> deleteSelectedDeadline());

        JPanel wrapper = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)) {
            @Override
            public int getBaseline(int width, int height) {
                return btnClearForm.getBaseline(width, height);
            }
        };
        wrapper.setOpaque(false);
        if (pnlScheduleForm.getLayout() instanceof GroupLayout groupLayout) {
            groupLayout.replace(btnClearForm, wrapper);
        }
        wrapper.add(btnClearForm);
        wrapper.add(btnDeleteDeadline);
    }

    private void deleteSelectedDeadline() {
        if (selectedDeadline == null) {
            SwingTheme.showValidationWarning(this, "Seleccione un evento en la tabla para eliminarlo.");
            return;
        }
        if (!SwingTheme.confirm(this, "Eliminar Evento",
                "¿Está seguro de eliminar el evento #" + selectedDeadline.getDeadlineId()
                + " (" + selectedDeadline.getDescription() + ")?")) {
            return;
        }
        try {
            int deletedId = selectedDeadline.getDeadlineId();
            service.deleteDeadline(selectedDeadline.getCaseId(), deletedId);
            clearForm();
            populateScheduleTable();
            SwingTheme.showInfo(this, "Evento eliminado",
                    "El evento #" + deletedId + " fue eliminado de la agenda.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }

    private void syncSelectionButtons() {
        boolean hasSelection = selectedDeadline != null && tblSchedule.getSelectedRow() >= 0;
        btnUpdateDeadline.setEnabled(canWrite && hasSelection);
        btnCompleteDeadline.setEnabled(canWrite && hasSelection && !selectedDeadline.isCompleted());
        btnDeleteDeadline.setEnabled(canWrite && hasSelection);
    }

    private void loadSelectedDeadlineFromTable() {
        int viewRow = tblSchedule.getSelectedRow();
        if (viewRow < 0) {
            selectedDeadline = null;
            return;
        }
        int modelRow = tblSchedule.convertRowIndexToModel(viewRow);
        int caseId = (Integer) tblSchedule.getModel().getValueAt(modelRow, 8);
        int dlId = (Integer) tblSchedule.getModel().getValueAt(modelRow, 9);
        CaseFile cf = service.findCaseById(caseId);
        selectedDeadline = null;
        if (cf != null) {
            suppressDirtyTracking = true;
            try {
                for (Deadline dl : cf.getDeadlines()) {
                    if (dl.getDeadlineId() == dlId) {
                        selectedDeadline = dl;
                        for (int i = 0; i < indexedCases.size(); i++) {
                            if (indexedCases.get(i).getCaseId() == caseId) {
                                cmbCase.setSelectedIndex(i);
                                break;
                            }
                        }
                        if (dl.getType() != null) {
                            cmbDeadlineType.setSelectedIndex(dl.getType().ordinal());
                        }
                        txtDescription.setText(dl.getDescription());
                        txtDisposition.setText(dl.getDisposition());
                        txtTargetDate.setText(String.valueOf(dl.getTargetDate()));
                        cmbAssignedUser.setSelectedItem(dl.getAssignedUser());
                        break;
                    }
                }
                formDirty = false;
            } finally {
                suppressDirtyTracking = false;
            }
        }
    }

    private void refreshAllData() {
        indexedCases = new ArrayList<>(service.getCaseFiles());
        cmbCase.removeAllItems();
        for (CaseFile cf : indexedCases) {
            cmbCase.addItem(cf.getDocketNumber() + " — " + cf.getTitle());
        }

        cmbAssignedUser.removeAllItems();
        for (User u : service.getActiveUsers()) {
            cmbAssignedUser.addItem(u.getEmail());
        }

        populateScheduleTable();
    }

    private void populateScheduleTable() {
        scheduleModel.setRowCount(0);
        selectedDeadline = null;
        syncSelectionButtons();
        int stateIdx = cmbFilterState.getSelectedIndex();

        for (Deadline dl : service.getAllScheduleDeadlines()) {
            int rem = dl.calculateRemainingDays();
            if (stateIdx == 1 && dl.isCompleted()) {
                continue;
            }
            if (stateIdx == 2 && !dl.isCompleted()) {
                continue;
            }
            if (stateIdx == 3 && (dl.isCompleted() || rem >= 0)) {
                continue;
            }

            CaseFile cf = service.findCaseById(dl.getCaseId());
            String docket = (cf != null) ? cf.getDocketNumber() : "N/A";
            String termText;
            String stateText;
            if (dl.isCompleted()) {
                termText = "Finalizada";
                stateText = "COMPLETADA";
            } else if (rem < 0) {
                termText = "Hace " + Math.abs(rem) + " día(s)";
                stateText = "VENCIDA";
            } else if (rem == 0) {
                termText = "Hoy";
                stateText = "PENDIENTE";
            } else {
                termText = "En " + rem + " día(s)";
                stateText = "PENDIENTE";
            }

            scheduleModel.addRow(new Object[]{
                dl.getTargetDate(),
                termText,
                docket,
                dl.getType() != null ? dl.getType().getDisplayName() : "N/A",
                dl.getDescription(),
                dl.getDisposition(),
                dl.getAssignedUser(),
                stateText,
                dl.getCaseId(),
                dl.getDeadlineId()
            });
        }
    }

    private String readAssignedUserInput() {
        Object editorVal = cmbAssignedUser.getEditor().getItem();
        if (editorVal != null && !editorVal.toString().trim().isEmpty()) {
            return editorVal.toString().trim();
        }
        Object sel = cmbAssignedUser.getSelectedItem();
        return (sel != null) ? sel.toString().trim() : "";
    }

    private void clearForm() {
        suppressDirtyTracking = true;
        try {
            selectedDeadline = null;
            cmbCase.setEnabled(true);
            cmbDeadlineType.setEnabled(true);
            txtDescription.setText("");
            txtDisposition.setText("");
            txtTargetDate.setText(LocalDate.now().plusDays(7).toString());
            tblSchedule.clearSelection();
            syncSelectionButtons();
            formDirty = false;
        } finally {
            suppressDirtyTracking = false;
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
        pnlScheduleForm = new javax.swing.JPanel();
        lblCase = new javax.swing.JLabel();
        cmbCase = new javax.swing.JComboBox<>();
        lblType = new javax.swing.JLabel();
        cmbDeadlineType = new javax.swing.JComboBox<>();
        lblDescription = new javax.swing.JLabel();
        txtDescription = new javax.swing.JTextField();
        lblDisposition = new javax.swing.JLabel();
        txtDisposition = new javax.swing.JTextField();
        lblTargetDate = new javax.swing.JLabel();
        txtTargetDate = new javax.swing.JTextField();
        btnPickDate = new javax.swing.JButton();
        lblAssigned = new javax.swing.JLabel();
        cmbAssignedUser = new javax.swing.JComboBox<>();
        btnAddDeadline = new javax.swing.JButton();
        btnUpdateDeadline = new javax.swing.JButton();
        btnCompleteDeadline = new javax.swing.JButton();
        btnClearForm = new javax.swing.JButton();
        lblFilterState = new javax.swing.JLabel();
        cmbFilterState = new javax.swing.JComboBox<>();
        pnlScheduleTable = new javax.swing.JPanel();
        scrSchedule = new javax.swing.JScrollPane();
        tblSchedule = new javax.swing.JTable();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("LegalSync — Agenda");
        setMinimumSize(new java.awt.Dimension(1060, 660));

        pnlHeader.setBackground(new java.awt.Color(35, 35, 35));

        lblHeaderTitle.setFont(new java.awt.Font("SansSerif", 1, 18)); // NOI18N
        lblHeaderTitle.setForeground(new java.awt.Color(237, 237, 237));
        lblHeaderTitle.setText("Agenda de Audiencias y Plazos");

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
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 120, Short.MAX_VALUE)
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

        pnlScheduleForm.setBackground(new java.awt.Color(38, 38, 41));
        pnlScheduleForm.setBorder(javax.swing.BorderFactory.createTitledBorder("Programar Audiencia o Plazo"));

        lblCase.setText("Expediente:");

        lblType.setText("Tipo de evento:");

        lblDescription.setText("Título / Audiencia:");

        lblDisposition.setText("Disposición:");

        lblTargetDate.setText("Fecha:");

        btnPickDate.setText("Elegir fecha");
        btnPickDate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnPickDateActionPerformed(evt);
            }
        });

        lblAssigned.setText("Responsable:");

        cmbAssignedUser.setEditable(true);

        btnAddDeadline.setText("Programar Evento");
        btnAddDeadline.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnAddDeadlineActionPerformed(evt);
            }
        });

        btnUpdateDeadline.setText("Actualizar");
        btnUpdateDeadline.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnUpdateDeadlineActionPerformed(evt);
            }
        });

        btnCompleteDeadline.setText("Marcar Completada");
        btnCompleteDeadline.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCompleteDeadlineActionPerformed(evt);
            }
        });

        btnClearForm.setText("Limpiar");
        btnClearForm.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnClearFormActionPerformed(evt);
            }
        });

        lblFilterState.setText("Mostrar:");

        cmbFilterState.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmbFilterStateActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlScheduleFormLayout = new javax.swing.GroupLayout(pnlScheduleForm);
        pnlScheduleForm.setLayout(pnlScheduleFormLayout);
        pnlScheduleFormLayout.setHorizontalGroup(
            pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlScheduleFormLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(pnlScheduleFormLayout.createSequentialGroup()
                        .addGroup(pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblCase, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblDescription, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblTargetDate, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(8, 8, 8)
                        .addGroup(pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(cmbCase, 160, 290, Short.MAX_VALUE)
                            .addComponent(txtDescription, 160, 290, Short.MAX_VALUE)
                            .addGroup(pnlScheduleFormLayout.createSequentialGroup()
                                .addComponent(txtTargetDate, 100, 175, Short.MAX_VALUE)
                                .addGap(8, 8, 8)
                                .addComponent(btnPickDate)))
                        .addGap(18, 18, 18)
                        .addGroup(pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblType, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblDisposition, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblAssigned, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(8, 8, 8)
                        .addGroup(pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(cmbDeadlineType, 160, 290, Short.MAX_VALUE)
                            .addComponent(txtDisposition, 160, 290, Short.MAX_VALUE)
                            .addComponent(cmbAssignedUser, 160, 290, Short.MAX_VALUE)))
                    .addGroup(pnlScheduleFormLayout.createSequentialGroup()
                        .addComponent(btnAddDeadline)
                        .addGap(8, 8, 8)
                        .addComponent(btnUpdateDeadline)
                        .addGap(8, 8, 8)
                        .addComponent(btnCompleteDeadline)
                        .addGap(8, 8, 8)
                        .addComponent(btnClearForm)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 20, Short.MAX_VALUE)
                        .addComponent(lblFilterState)
                        .addGap(6, 6, 6)
                        .addComponent(cmbFilterState, javax.swing.GroupLayout.PREFERRED_SIZE, 185, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(12, 12, 12))
        );
        pnlScheduleFormLayout.setVerticalGroup(
            pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlScheduleFormLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addGroup(pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblCase)
                    .addComponent(cmbCase, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblType)
                    .addComponent(cmbDeadlineType, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblDescription)
                    .addComponent(txtDescription, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblDisposition)
                    .addComponent(txtDisposition, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblTargetDate)
                    .addComponent(txtTargetDate, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnPickDate)
                    .addComponent(lblAssigned)
                    .addComponent(cmbAssignedUser, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(12, 12, 12)
                .addGroup(pnlScheduleFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnAddDeadline)
                    .addComponent(btnUpdateDeadline)
                    .addComponent(btnCompleteDeadline)
                    .addComponent(btnClearForm)
                    .addComponent(lblFilterState)
                    .addComponent(cmbFilterState, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8))
        );

        pnlScheduleTable.setBackground(new java.awt.Color(38, 38, 41));
        pnlScheduleTable.setBorder(javax.swing.BorderFactory.createTitledBorder("Audiencias y Plazos Programados"));

        tblSchedule.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tblScheduleMouseClicked(evt);
            }
        });
        scrSchedule.setViewportView(tblSchedule);

        javax.swing.GroupLayout pnlScheduleTableLayout = new javax.swing.GroupLayout(pnlScheduleTable);
        pnlScheduleTable.setLayout(pnlScheduleTableLayout);
        pnlScheduleTableLayout.setHorizontalGroup(
            pnlScheduleTableLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlScheduleTableLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addComponent(scrSchedule)
                .addGap(8, 8, 8))
        );
        pnlScheduleTableLayout.setVerticalGroup(
            pnlScheduleTableLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlScheduleTableLayout.createSequentialGroup()
                .addGap(4, 4, 4)
                .addComponent(scrSchedule, javax.swing.GroupLayout.DEFAULT_SIZE, 310, Short.MAX_VALUE)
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
                    .addComponent(pnlScheduleForm, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(pnlScheduleTable, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(14, 14, 14))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(pnlHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(pnlScheduleForm, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(pnlScheduleTable, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(14, 14, 14))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void btnBackToMenuActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBackToMenuActionPerformed
        returnToMenu();
    }//GEN-LAST:event_btnBackToMenuActionPerformed

    private void cmbFilterStateActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmbFilterStateActionPerformed
        if (scheduleModel != null) {
            populateScheduleTable();
        }
    }//GEN-LAST:event_cmbFilterStateActionPerformed

    private void tblScheduleMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tblScheduleMouseClicked
        loadSelectedDeadlineFromTable();
        syncSelectionButtons();
    }//GEN-LAST:event_tblScheduleMouseClicked

    private void btnAddDeadlineActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnAddDeadlineActionPerformed
        int caseIdx = cmbCase.getSelectedIndex();
        if (caseIdx < 0 || caseIdx >= indexedCases.size()) {
            SwingTheme.showValidationWarning(this, "Seleccione un expediente válido.");
            return;
        }
        String desc = txtDescription.getText().trim();
        String disp = txtDisposition.getText().trim();
        String assigned = readAssignedUserInput();
        if (desc.isEmpty() || disp.isEmpty() || assigned.isEmpty()) {
            SwingTheme.showValidationWarning(this,
                    "Complete el título, la disposición y el responsable asignado.");
            return;
        }

        try {
            LocalDate targetDate = ConsoleInputValidator.parseDateStrict(txtTargetDate.getText().trim());
            DeadlineType type = DeadlineType.values()[cmbDeadlineType.getSelectedIndex()];
            Deadline created = service.getCaseService().addDeadline(
                    indexedCases.get(caseIdx).getCaseId(),
                    desc, disp, type, targetDate, assigned
            );
            clearForm();
            populateScheduleTable();
            SwingTheme.showInfo(this, "Evento programado",
                    "Evento programado correctamente (faltan " + created.calculateRemainingDays() + " días).");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnAddDeadlineActionPerformed

    private void btnUpdateDeadlineActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnUpdateDeadlineActionPerformed
        if (selectedDeadline == null) {
            SwingTheme.showValidationWarning(this, "Seleccione primero un evento en la tabla inferior.");
            return;
        }
        try {
            LocalDate targetDate = ConsoleInputValidator.parseDateStrict(txtTargetDate.getText().trim());
            service.getCaseService().updateDeadline(
                    selectedDeadline.getCaseId(),
                    selectedDeadline.getDeadlineId(),
                    txtDescription.getText().trim(),
                    txtDisposition.getText().trim(),
                    targetDate,
                    readAssignedUserInput()
            );
            clearForm();
            populateScheduleTable();
            SwingTheme.showInfo(this, "Evento actualizado", "Los datos de la agenda fueron actualizados.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnUpdateDeadlineActionPerformed

    private void btnCompleteDeadlineActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCompleteDeadlineActionPerformed
        if (selectedDeadline == null) {
            SwingTheme.showValidationWarning(this, "Seleccione un evento en la tabla para marcarlo como completado.");
            return;
        }
        if (selectedDeadline.isCompleted()) {
            SwingTheme.showInfo(this, "Evento ya completado", "Este evento ya se encuentra marcado como completado.");
            return;
        }
        try {
            service.completeDeadlineTask(selectedDeadline.getCaseId(), selectedDeadline.getDeadlineId());
            clearForm();
            populateScheduleTable();
            SwingTheme.showInfo(this, "Evento completado", "El evento fue marcado como completado.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnCompleteDeadlineActionPerformed

    private void btnClearFormActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnClearFormActionPerformed
        clearForm();
    }//GEN-LAST:event_btnClearFormActionPerformed

    private void btnPickDateActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnPickDateActionPerformed
        if (txtTargetDate.isEnabled()) {
            SwingTheme.showDatePicker(btnPickDate, txtTargetDate);
        }
    }//GEN-LAST:event_btnPickDateActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnAddDeadline;
    private javax.swing.JButton btnBackToMenu;
    private javax.swing.JButton btnClearForm;
    private javax.swing.JButton btnCompleteDeadline;
    private javax.swing.JButton btnPickDate;
    private javax.swing.JButton btnUpdateDeadline;
    private javax.swing.JComboBox<String> cmbAssignedUser;
    private javax.swing.JComboBox<String> cmbCase;
    private javax.swing.JComboBox<String> cmbDeadlineType;
    private javax.swing.JComboBox<String> cmbFilterState;
    private javax.swing.JLabel lblAssigned;
    private javax.swing.JLabel lblCase;
    private javax.swing.JLabel lblConnectionBadge;
    private javax.swing.JLabel lblDescription;
    private javax.swing.JLabel lblDisposition;
    private javax.swing.JLabel lblFilterState;
    private javax.swing.JLabel lblHeaderTitle;
    private javax.swing.JLabel lblTargetDate;
    private javax.swing.JLabel lblType;
    private javax.swing.JPanel pnlHeader;
    private javax.swing.JPanel pnlScheduleForm;
    private javax.swing.JPanel pnlScheduleTable;
    private javax.swing.JScrollPane scrSchedule;
    private javax.swing.JTable tblSchedule;
    private javax.swing.JTextField txtDescription;
    private javax.swing.JTextField txtDisposition;
    private javax.swing.JTextField txtTargetDate;
    // End of variables declaration//GEN-END:variables
}
