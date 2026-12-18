package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import java.awt.Color;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * NetBeans JFrame Form managing law-firm clients and case defendants with
 * separate entity/search controls, selection-gated Update/Delete buttons,
 * visual RBAC enforcement, and live persistence synchronization.
 *
 * @author CodeLex Team, ESPE
 */
public class FrmClients extends javax.swing.JFrame {

    private static final long serialVersionUID = 1L;
    private static final String SEARCH_PLACEHOLDER = "Buscar por nombre, cédula o RUC...";
    private static final Color SEARCH_PLACEHOLDER_COLOR = new Color(0x7A, 0x7A, 0x82);

    private final FrmLegalSync parentMenu;
    private final GuiStorageSession storageSession;
    private final LegalSyncService service;
    private DefaultTableModel clientsTableModel;
    private DefaultTableModel defendantsTableModel;
    private Integer selectedClientId = null;
    private Integer selectedDefendantCaseId = null;
    private boolean canWrite = false;
    private boolean showingSearchPlaceholder = false;
    private boolean formDirty = false;
    private boolean suppressDirtyTracking = false;

    public FrmClients() {
        this(null, new GuiStorageSession());
    }

    public FrmClients(FrmLegalSync parentMenu, GuiStorageSession storageSession) {
        SwingTheme.installLookAndFeel();
        this.parentMenu = parentMenu;
        this.storageSession = storageSession;
        this.service = storageSession.getService();
        initComponents();
        configureForm();
        refreshTables();
    }

    private void configureForm() {
        if (parentMenu != null) {
            parentMenu.installSecondaryNavigationBar(this, this::confirmCanLeave);
        }
        SwingTheme.applyExecutiveDarkTheme(this);
        SwingTheme.applyWindowIcon(this);

        SwingTheme.stylePrimaryButton(btnRegisterClient);
        SwingTheme.stylePrimaryButton(btnUpdateDefendant);
        SwingTheme.styleSecondaryButton(btnUpdateClient);
        SwingTheme.styleSecondaryButton(btnClearClient);
        SwingTheme.styleSecondaryButton(btnSearchClients);
        SwingTheme.styleSecondaryButton(btnShowAllClients);
        SwingTheme.styleSecondaryButton(btnBackToMenu);
        SwingTheme.styleDangerButton(btnDeleteClient);

        lblHeaderTitle.setForeground(SwingTheme.TEXT_PRIMARY);
        lblClientsCount.setForeground(SwingTheme.TEXT_SECONDARY);

        SwingTheme.updateConnectionBadge(
                lblConnectionBadge,
                storageSession.isCloudConnected(),
                storageSession.getConnectionBadgeText(),
                storageSession.getStatusDetail()
        );

        clientsTableModel = SwingTheme.createNonEditableTableModel(
                "Cédula / RUC", "Nombre o Razón Social",
                "Teléfono", "Correo Electrónico", "Dirección", "ID"
        );
        tblClients.setModel(clientsTableModel);
        SwingTheme.styleTable(tblClients);
        SwingTheme.configureColumnWidths(
                tblClients, new int[]{125, 245, 115, 215, 250, 0}, 0
        );
        SwingTheme.hideColumnInView(tblClients, 5);

        applySearchPlaceholder();
        txtClientSearch.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                clearSearchPlaceholderIfActive();
            }

            @Override
            public void focusLost(FocusEvent e) {
                if (txtClientSearch.getText().trim().isEmpty()) {
                    applySearchPlaceholder();
                }
            }
        });

        defendantsTableModel = SwingTheme.createNonEditableTableModel(
                "Juicio", "Cédula / RUC", "Demandado",
                "Teléfono / Contacto", "Dirección", "ID Caso"
        );
        tblDefendants.setModel(defendantsTableModel);
        SwingTheme.styleTable(tblDefendants);
        SwingTheme.configureColumnWidths(
                tblDefendants, new int[]{150, 125, 230, 150, 240, 0}, 0
        );
        SwingTheme.hideColumnInView(tblDefendants, 5);

        User current = service.getCurrentUser();
        this.canWrite = current != null && current.hasPermission(Permissible.PERMISSION_WRITE);
        btnRegisterClient.setEnabled(canWrite);
        btnUpdateClient.setEnabled(false);
        btnDeleteClient.setEnabled(false);
        btnDeleteClient.setVisible(canWrite);
        btnUpdateDefendant.setEnabled(false);

        if (!canWrite) {
            String readOnlyMsg = "Modo solo lectura: su rol solo permite consultar y buscar clientes.";
            btnRegisterClient.setToolTipText(readOnlyMsg);
            btnUpdateClient.setToolTipText(readOnlyMsg);
            btnDeleteClient.setToolTipText(readOnlyMsg);
            btnUpdateDefendant.setToolTipText(readOnlyMsg);
        }

        tblClients.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectedClientFromTable();
                syncClientActionButtons();
            }
        });

        tblDefendants.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectedDefendantFromTable();
                syncDefendantActionButtons();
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
        }, txtClientIdNumber, txtClientName, txtClientPhone, txtClientEmail,
                txtClientAddress, txtDefName, txtDefContact, txtDefAddress);
    }

    private boolean confirmCanLeave() {
        return !formDirty || SwingTheme.confirmDiscardUnsavedChanges(this);
    }

    private void syncClientActionButtons() {
        boolean hasSelection = tblClients.getSelectedRow() >= 0 && selectedClientId != null;
        btnUpdateClient.setEnabled(canWrite && hasSelection);
        btnDeleteClient.setEnabled(canWrite && hasSelection);
    }

    private void syncDefendantActionButtons() {
        boolean hasSelection = tblDefendants.getSelectedRow() >= 0 && selectedDefendantCaseId != null;
        btnUpdateDefendant.setEnabled(canWrite && hasSelection);
    }

    private void applySearchPlaceholder() {
        showingSearchPlaceholder = true;
        txtClientSearch.setText(SEARCH_PLACEHOLDER);
        txtClientSearch.setForeground(SEARCH_PLACEHOLDER_COLOR);
    }

    private void clearSearchPlaceholderIfActive() {
        if (showingSearchPlaceholder) {
            showingSearchPlaceholder = false;
            txtClientSearch.setText("");
            txtClientSearch.setForeground(SwingTheme.TEXT_PRIMARY);
        }
    }

    private String getEffectiveSearchQuery() {
        if (showingSearchPlaceholder) {
            return "";
        }
        return txtClientSearch.getText().trim();
    }

    private void loadSelectedClientFromTable() {
        int viewRow = tblClients.getSelectedRow();
        if (viewRow < 0) {
            selectedClientId = null;
            return;
        }
        int modelRow = tblClients.convertRowIndexToModel(viewRow);
        selectedClientId = (Integer) tblClients.getModel().getValueAt(modelRow, 5);
        Client c = service.findClientById(selectedClientId);
        if (c != null) {
            suppressDirtyTracking = true;
            try {
                txtClientIdNumber.setText(c.getIdNumber());
                txtClientIdNumber.setEditable(false);
                txtClientName.setText(c.getName());
                txtClientPhone.setText(c.getPhone());
                txtClientEmail.setText(c.getEmail());
                txtClientAddress.setText(c.getAddress());
                formDirty = false;
            } finally {
                suppressDirtyTracking = false;
            }
        }
    }

    private void loadSelectedDefendantFromTable() {
        int viewRow = tblDefendants.getSelectedRow();
        if (viewRow < 0) {
            selectedDefendantCaseId = null;
            return;
        }
        int modelRow = tblDefendants.convertRowIndexToModel(viewRow);
        selectedDefendantCaseId = (Integer) tblDefendants.getModel().getValueAt(modelRow, 5);
        CaseFile cf = service.findCaseById(selectedDefendantCaseId);
        if (cf != null && cf.getDefendant() != null) {
            suppressDirtyTracking = true;
            try {
                Defendant def = cf.getDefendant();
                txtDefCaseInfo.setText(cf.getDocketNumber() + " (" + cf.getTitle() + ")");
                txtDefIdNumber.setText(def.getIdNumber());
                txtDefName.setText(def.getName());
                txtDefContact.setText(def.getContactInfo());
                txtDefAddress.setText(def.getAddress());
                formDirty = false;
            } finally {
                suppressDirtyTracking = false;
            }
        }
    }

    private void refreshTables() {
        String query = getEffectiveSearchQuery();
        List<Client> displayedClients = service.searchClients(query);
        int totalClients = service.getClients().size();

        clientsTableModel.setRowCount(0);
        for (Client c : displayedClients) {
            clientsTableModel.addRow(new Object[]{
                c.getIdNumber(),
                c.getName(),
                c.getPhone(),
                c.getEmail(),
                c.getAddress(),
                c.getClientId()
            });
        }

        if (query.isEmpty()) {
            lblClientsCount.setText("Total: " + totalClients + " cliente(s)");
        } else {
            lblClientsCount.setText("Encontrados: " + displayedClients.size() + " de " + totalClients);
        }

        defendantsTableModel.setRowCount(0);
        for (CaseFile cf : service.getCaseFiles()) {
            Defendant def = cf.getDefendant();
            if (def != null) {
                defendantsTableModel.addRow(new Object[]{
                    cf.getDocketNumber(),
                    def.getIdNumber(),
                    def.getName(),
                    def.getContactInfo(),
                    def.getAddress(),
                    cf.getCaseId()
                });
            }
        }
        syncClientActionButtons();
        syncDefendantActionButtons();
    }

    private void clearClientForm() {
        suppressDirtyTracking = true;
        try {
            selectedClientId = null;
            txtClientIdNumber.setText("");
            txtClientIdNumber.setEditable(true);
            txtClientName.setText("");
            txtClientPhone.setText("");
            txtClientEmail.setText("");
            txtClientAddress.setText("");
            tblClients.clearSelection();
            syncClientActionButtons();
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
     * Switches to the Clients tab with a clean form and focuses the ID/RUC input
     * for new client registration.
     */
    public void openForNewClient() {
        if (tbdParties.getTabCount() > 0) {
            tbdParties.setSelectedIndex(0);
        }
        clearClientForm();
        SwingUtilities.invokeLater(() -> txtClientIdNumber.requestFocusInWindow());
    }

    /**
     * Switches to the Clients tab and focuses the search bar for client lookup
     * and management.
     */
    public void openForClientSearch() {
        if (tbdParties.getTabCount() > 0) {
            tbdParties.setSelectedIndex(0);
        }
        SwingUtilities.invokeLater(() -> txtClientSearch.requestFocusInWindow());
    }

    /**
     * Switches directly to the Defendants tab, pre-selecting the first linked
     * defendant record when available and focusing the defendant name field.
     */
    public void openForDefendantManagement() {
        if (tbdParties.getTabCount() > 1) {
            tbdParties.setSelectedIndex(1);
        }
        if (tblDefendants.getRowCount() > 0) {
            tblDefendants.setRowSelectionInterval(0, 0);
            loadSelectedDefendantFromTable();
            syncDefendantActionButtons();
            SwingUtilities.invokeLater(() -> txtDefName.requestFocusInWindow());
        } else {
            SwingUtilities.invokeLater(() -> tblDefendants.requestFocusInWindow());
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
        tbdParties = new javax.swing.JTabbedPane();
        pnlClientsTab = new javax.swing.JPanel();
        pnlClientForm = new javax.swing.JPanel();
        lblClientIdNum = new javax.swing.JLabel();
        txtClientIdNumber = new javax.swing.JTextField();
        lblClientName = new javax.swing.JLabel();
        txtClientName = new javax.swing.JTextField();
        lblClientPhone = new javax.swing.JLabel();
        txtClientPhone = new javax.swing.JTextField();
        lblClientEmail = new javax.swing.JLabel();
        txtClientEmail = new javax.swing.JTextField();
        lblClientAddress = new javax.swing.JLabel();
        txtClientAddress = new javax.swing.JTextField();
        btnRegisterClient = new javax.swing.JButton();
        btnUpdateClient = new javax.swing.JButton();
        btnClearClient = new javax.swing.JButton();
        btnDeleteClient = new javax.swing.JButton();
        pnlClientSearch = new javax.swing.JPanel();
        lblClientSearch = new javax.swing.JLabel();
        txtClientSearch = new javax.swing.JTextField();
        btnSearchClients = new javax.swing.JButton();
        btnShowAllClients = new javax.swing.JButton();
        lblClientsCount = new javax.swing.JLabel();
        scrClients = new javax.swing.JScrollPane();
        tblClients = new javax.swing.JTable();
        pnlDefendantsTab = new javax.swing.JPanel();
        pnlDefendantForm = new javax.swing.JPanel();
        lblDefCase = new javax.swing.JLabel();
        txtDefCaseInfo = new javax.swing.JTextField();
        lblDefIdNum = new javax.swing.JLabel();
        txtDefIdNumber = new javax.swing.JTextField();
        lblDefName = new javax.swing.JLabel();
        txtDefName = new javax.swing.JTextField();
        lblDefContact = new javax.swing.JLabel();
        txtDefContact = new javax.swing.JTextField();
        lblDefAddress = new javax.swing.JLabel();
        txtDefAddress = new javax.swing.JTextField();
        btnUpdateDefendant = new javax.swing.JButton();
        scrDefendants = new javax.swing.JScrollPane();
        tblDefendants = new javax.swing.JTable();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("LegalSync — Clientes y Demandados");
        setMinimumSize(new java.awt.Dimension(1060, 670));

        pnlHeader.setBackground(new java.awt.Color(35, 35, 35));

        lblHeaderTitle.setFont(new java.awt.Font("SansSerif", 1, 18)); // NOI18N
        lblHeaderTitle.setForeground(new java.awt.Color(237, 237, 237));
        lblHeaderTitle.setText("Clientes y Demandados");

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

        pnlClientsTab.setBackground(new java.awt.Color(28, 28, 30));

        pnlClientForm.setBackground(new java.awt.Color(38, 38, 41));
        pnlClientForm.setBorder(javax.swing.BorderFactory.createTitledBorder("Datos del Cliente"));

        lblClientIdNum.setText("Cédula / RUC:");

        lblClientName.setText("Nombre / Razón Social:");

        lblClientPhone.setText("Teléfono:");

        lblClientEmail.setText("Correo electrónico:");

        lblClientAddress.setText("Dirección:");

        btnRegisterClient.setText("Guardar Cliente");
        btnRegisterClient.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRegisterClientActionPerformed(evt);
            }
        });

        btnUpdateClient.setText("Actualizar");
        btnUpdateClient.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnUpdateClientActionPerformed(evt);
            }
        });

        btnClearClient.setText("Limpiar");
        btnClearClient.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnClearClientActionPerformed(evt);
            }
        });

        btnDeleteClient.setText("Eliminar");
        btnDeleteClient.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnDeleteClientActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlClientFormLayout = new javax.swing.GroupLayout(pnlClientForm);
        pnlClientForm.setLayout(pnlClientFormLayout);
        pnlClientFormLayout.setHorizontalGroup(
            pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlClientFormLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addGroup(pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(pnlClientFormLayout.createSequentialGroup()
                        .addGroup(pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblClientIdNum, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblClientPhone, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblClientAddress, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(8, 8, 8)
                        .addGroup(pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(pnlClientFormLayout.createSequentialGroup()
                                .addGroup(pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(txtClientIdNumber, javax.swing.GroupLayout.DEFAULT_SIZE, 265, Short.MAX_VALUE)
                                    .addComponent(txtClientPhone, javax.swing.GroupLayout.DEFAULT_SIZE, 265, Short.MAX_VALUE))
                                .addGap(20, 20, 20)
                                .addGroup(pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(lblClientName, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(lblClientEmail, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGap(8, 8, 8)
                                .addGroup(pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(txtClientName, javax.swing.GroupLayout.DEFAULT_SIZE, 295, Short.MAX_VALUE)
                                    .addComponent(txtClientEmail, javax.swing.GroupLayout.DEFAULT_SIZE, 295, Short.MAX_VALUE)))
                            .addComponent(txtClientAddress)))
                    .addGroup(pnlClientFormLayout.createSequentialGroup()
                        .addComponent(btnRegisterClient)
                        .addGap(8, 8, 8)
                        .addComponent(btnUpdateClient)
                        .addGap(8, 8, 8)
                        .addComponent(btnClearClient)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 430, Short.MAX_VALUE)
                        .addComponent(btnDeleteClient)))
                .addGap(14, 14, 14))
        );
        pnlClientFormLayout.setVerticalGroup(
            pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlClientFormLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addGroup(pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblClientIdNum)
                    .addComponent(txtClientIdNumber, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblClientName)
                    .addComponent(txtClientName, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblClientPhone)
                    .addComponent(txtClientPhone, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblClientEmail)
                    .addComponent(txtClientEmail, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblClientAddress)
                    .addComponent(txtClientAddress, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(12, 12, 12)
                .addGroup(pnlClientFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnRegisterClient)
                    .addComponent(btnUpdateClient)
                    .addComponent(btnClearClient)
                    .addComponent(btnDeleteClient))
                .addGap(8, 8, 8))
        );

        pnlClientSearch.setBackground(new java.awt.Color(38, 38, 41));
        pnlClientSearch.setBorder(javax.swing.BorderFactory.createTitledBorder("Búsqueda de Clientes"));

        lblClientSearch.setText("Buscar cliente:");

        txtClientSearch.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txtClientSearchActionPerformed(evt);
            }
        });

        btnSearchClients.setText("Buscar");
        btnSearchClients.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnSearchClientsActionPerformed(evt);
            }
        });

        btnShowAllClients.setText("Mostrar Todos");
        btnShowAllClients.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnShowAllClientsActionPerformed(evt);
            }
        });

        lblClientsCount.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        lblClientsCount.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        lblClientsCount.setText("0 clientes");

        javax.swing.GroupLayout pnlClientSearchLayout = new javax.swing.GroupLayout(pnlClientSearch);
        pnlClientSearch.setLayout(pnlClientSearchLayout);
        pnlClientSearchLayout.setHorizontalGroup(
            pnlClientSearchLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlClientSearchLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(lblClientSearch)
                .addGap(10, 10, 10)
                .addComponent(txtClientSearch, javax.swing.GroupLayout.PREFERRED_SIZE, 310, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(btnSearchClients)
                .addGap(8, 8, 8)
                .addComponent(btnShowAllClients)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 120, Short.MAX_VALUE)
                .addComponent(lblClientsCount, javax.swing.GroupLayout.PREFERRED_SIZE, 190, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(14, 14, 14))
        );
        pnlClientSearchLayout.setVerticalGroup(
            pnlClientSearchLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlClientSearchLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(pnlClientSearchLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblClientSearch)
                    .addComponent(txtClientSearch, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnSearchClients)
                    .addComponent(btnShowAllClients)
                    .addComponent(lblClientsCount))
                .addGap(6, 6, 6))
        );

        tblClients.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tblClientsMouseClicked(evt);
            }
        });
        scrClients.setViewportView(tblClients);

        javax.swing.GroupLayout pnlClientsTabLayout = new javax.swing.GroupLayout(pnlClientsTab);
        pnlClientsTab.setLayout(pnlClientsTabLayout);
        pnlClientsTabLayout.setHorizontalGroup(
            pnlClientsTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlClientsTabLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlClientsTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlClientForm, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(pnlClientSearch, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(scrClients))
                .addGap(12, 12, 12))
        );
        pnlClientsTabLayout.setVerticalGroup(
            pnlClientsTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlClientsTabLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addComponent(pnlClientForm, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(8, 8, 8)
                .addComponent(pnlClientSearch, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(8, 8, 8)
                .addComponent(scrClients, javax.swing.GroupLayout.DEFAULT_SIZE, 220, Short.MAX_VALUE)
                .addGap(10, 10, 10))
        );

        tbdParties.addTab("Clientes", pnlClientsTab);

        pnlDefendantsTab.setBackground(new java.awt.Color(28, 28, 30));

        pnlDefendantForm.setBackground(new java.awt.Color(38, 38, 41));
        pnlDefendantForm.setBorder(javax.swing.BorderFactory.createTitledBorder("Datos del Demandado"));

        lblDefCase.setText("Expediente vinculado:");

        txtDefCaseInfo.setEditable(false);

        lblDefIdNum.setText("Cédula / RUC:");

        txtDefIdNumber.setEditable(false);

        lblDefName.setText("Nombre demandado:");

        lblDefContact.setText("Teléfono / Contacto:");

        lblDefAddress.setText("Dirección:");

        btnUpdateDefendant.setText("Guardar Cambios");
        btnUpdateDefendant.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnUpdateDefendantActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlDefendantFormLayout = new javax.swing.GroupLayout(pnlDefendantForm);
        pnlDefendantForm.setLayout(pnlDefendantFormLayout);
        pnlDefendantFormLayout.setHorizontalGroup(
            pnlDefendantFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlDefendantFormLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addGroup(pnlDefendantFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(pnlDefendantFormLayout.createSequentialGroup()
                        .addGroup(pnlDefendantFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblDefCase, javax.swing.GroupLayout.PREFERRED_SIZE, 145, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblDefName, javax.swing.GroupLayout.PREFERRED_SIZE, 145, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblDefAddress, javax.swing.GroupLayout.PREFERRED_SIZE, 145, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(8, 8, 8)
                        .addGroup(pnlDefendantFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(txtDefCaseInfo, javax.swing.GroupLayout.DEFAULT_SIZE, 280, Short.MAX_VALUE)
                            .addComponent(txtDefName, javax.swing.GroupLayout.DEFAULT_SIZE, 280, Short.MAX_VALUE)
                            .addComponent(txtDefAddress, javax.swing.GroupLayout.DEFAULT_SIZE, 280, Short.MAX_VALUE))
                        .addGap(20, 20, 20)
                        .addGroup(pnlDefendantFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblDefIdNum, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblDefContact, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(8, 8, 8)
                        .addGroup(pnlDefendantFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(txtDefIdNumber, javax.swing.GroupLayout.DEFAULT_SIZE, 280, Short.MAX_VALUE)
                            .addComponent(txtDefContact, javax.swing.GroupLayout.DEFAULT_SIZE, 280, Short.MAX_VALUE)))
                    .addGroup(pnlDefendantFormLayout.createSequentialGroup()
                        .addComponent(btnUpdateDefendant)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 400, Short.MAX_VALUE)))
                .addGap(14, 14, 14))
        );
        pnlDefendantFormLayout.setVerticalGroup(
            pnlDefendantFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlDefendantFormLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addGroup(pnlDefendantFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblDefCase)
                    .addComponent(txtDefCaseInfo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblDefIdNum)
                    .addComponent(txtDefIdNumber, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlDefendantFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblDefName)
                    .addComponent(txtDefName, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblDefContact)
                    .addComponent(txtDefContact, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlDefendantFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblDefAddress)
                    .addComponent(txtDefAddress, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(10, 10, 10)
                .addComponent(btnUpdateDefendant)
                .addGap(8, 8, 8))
        );

        tblDefendants.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tblDefendantsMouseClicked(evt);
            }
        });
        scrDefendants.setViewportView(tblDefendants);

        javax.swing.GroupLayout pnlDefendantsTabLayout = new javax.swing.GroupLayout(pnlDefendantsTab);
        pnlDefendantsTab.setLayout(pnlDefendantsTabLayout);
        pnlDefendantsTabLayout.setHorizontalGroup(
            pnlDefendantsTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlDefendantsTabLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlDefendantsTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlDefendantForm, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(scrDefendants))
                .addGap(12, 12, 12))
        );
        pnlDefendantsTabLayout.setVerticalGroup(
            pnlDefendantsTabLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlDefendantsTabLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addComponent(pnlDefendantForm, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(scrDefendants, javax.swing.GroupLayout.DEFAULT_SIZE, 270, Short.MAX_VALUE)
                .addGap(10, 10, 10))
        );

        tbdParties.addTab("Demandados", pnlDefendantsTab);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(pnlHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(tbdParties)
                .addGap(14, 14, 14))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(pnlHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(12, 12, 12)
                .addComponent(tbdParties)
                .addGap(14, 14, 14))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void btnBackToMenuActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBackToMenuActionPerformed
        returnToMenu();
    }//GEN-LAST:event_btnBackToMenuActionPerformed

    private void tblClientsMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tblClientsMouseClicked
        loadSelectedClientFromTable();
        syncClientActionButtons();
    }//GEN-LAST:event_tblClientsMouseClicked

    private void btnRegisterClientActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRegisterClientActionPerformed
        try {
            Client created = service.registerClient(
                    txtClientIdNumber.getText().trim(),
                    txtClientName.getText().trim(),
                    txtClientPhone.getText().trim(),
                    txtClientEmail.getText().trim(),
                    txtClientAddress.getText().trim()
            );
            clearClientForm();
            refreshTables();
            SwingTheme.showInfo(this, "Cliente guardado",
                    "Cliente #" + created.getClientId() + " (" + created.getName() + ") registrado correctamente.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnRegisterClientActionPerformed

    private void btnUpdateClientActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnUpdateClientActionPerformed
        if (selectedClientId == null) {
            SwingTheme.showValidationWarning(this, "Seleccione primero un cliente en la tabla para actualizarlo.");
            return;
        }
        try {
            Client updated = service.updateClient(
                    selectedClientId,
                    txtClientName.getText().trim(),
                    txtClientPhone.getText().trim(),
                    txtClientEmail.getText().trim(),
                    txtClientAddress.getText().trim()
            );
            refreshTables();
            formDirty = false;
            SwingTheme.showInfo(this, "Cliente actualizado",
                    "Los datos de '" + updated.getName() + "' fueron actualizados correctamente.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnUpdateClientActionPerformed

    private void btnDeleteClientActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnDeleteClientActionPerformed
        if (selectedClientId == null) {
            SwingTheme.showValidationWarning(this, "Seleccione primero un cliente en la tabla para eliminarlo.");
            return;
        }
        Client target = service.findClientById(selectedClientId);
        String clientName = (target != null && target.getName() != null) ? target.getName() : "Cliente #" + selectedClientId;
        String clientIdNum = (target != null && target.getIdNumber() != null) ? target.getIdNumber() : "N/A";
        String targetLabel = "#" + selectedClientId + " — " + clientName + " (CI/RUC: " + clientIdNum + ")";

        Object[] options = {"Eliminar", "Cancelar"};
        int confirmation = JOptionPane.showOptionDialog(
                this,
                "¿Eliminar definitivamente a " + clientName + " (CI/RUC: " + clientIdNum + ")? Esta acción no se puede deshacer.",
                "Confirmar eliminación",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                options,
                options[1]
        );
        if (confirmation != 0) {
            return;
        }

        try {
            service.deleteClient(service.getCurrentUser(), selectedClientId);
            clearClientForm();
            refreshTables();
            SwingTheme.showInfo(this, "Cliente eliminado",
                    "El cliente " + targetLabel + " fue eliminado exitosamente.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnDeleteClientActionPerformed

    private void btnClearClientActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnClearClientActionPerformed
        clearClientForm();
    }//GEN-LAST:event_btnClearClientActionPerformed

    private void btnSearchClientsActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnSearchClientsActionPerformed
        refreshTables();
    }//GEN-LAST:event_btnSearchClientsActionPerformed

    private void btnShowAllClientsActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnShowAllClientsActionPerformed
        if (txtClientSearch.isFocusOwner()) {
            showingSearchPlaceholder = false;
            txtClientSearch.setText("");
            txtClientSearch.setForeground(SwingTheme.TEXT_PRIMARY);
        } else {
            applySearchPlaceholder();
        }
        refreshTables();
    }//GEN-LAST:event_btnShowAllClientsActionPerformed

    private void txtClientSearchActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txtClientSearchActionPerformed
        refreshTables();
    }//GEN-LAST:event_txtClientSearchActionPerformed

    private void tblDefendantsMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tblDefendantsMouseClicked
        loadSelectedDefendantFromTable();
        syncDefendantActionButtons();
    }//GEN-LAST:event_tblDefendantsMouseClicked

    private void btnUpdateDefendantActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnUpdateDefendantActionPerformed
        if (selectedDefendantCaseId == null) {
            SwingTheme.showValidationWarning(this, "Seleccione primero un demandado en la tabla inferior.");
            return;
        }
        String name = txtDefName.getText().trim();
        if (name.isEmpty()) {
            SwingTheme.showValidationWarning(this, "El nombre completo del demandado no puede quedar vacío.");
            return;
        }
        try {
            service.getCaseService().updateCaseDefendant(
                    selectedDefendantCaseId,
                    name,
                    txtDefContact.getText().trim(),
                    txtDefAddress.getText().trim()
            );
            refreshTables();
            formDirty = false;
            SwingTheme.showInfo(this, "Demandado actualizado",
                    "Los datos del demandado fueron actualizados correctamente.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnUpdateDefendantActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnBackToMenu;
    private javax.swing.JButton btnClearClient;
    private javax.swing.JButton btnDeleteClient;
    private javax.swing.JButton btnRegisterClient;
    private javax.swing.JButton btnSearchClients;
    private javax.swing.JButton btnShowAllClients;
    private javax.swing.JButton btnUpdateClient;
    private javax.swing.JButton btnUpdateDefendant;
    private javax.swing.JLabel lblClientAddress;
    private javax.swing.JLabel lblClientEmail;
    private javax.swing.JLabel lblClientIdNum;
    private javax.swing.JLabel lblClientName;
    private javax.swing.JLabel lblClientPhone;
    private javax.swing.JLabel lblClientSearch;
    private javax.swing.JLabel lblClientsCount;
    private javax.swing.JLabel lblConnectionBadge;
    private javax.swing.JLabel lblDefAddress;
    private javax.swing.JLabel lblDefCase;
    private javax.swing.JLabel lblDefContact;
    private javax.swing.JLabel lblDefIdNum;
    private javax.swing.JLabel lblDefName;
    private javax.swing.JLabel lblHeaderTitle;
    private javax.swing.JPanel pnlClientForm;
    private javax.swing.JPanel pnlClientSearch;
    private javax.swing.JPanel pnlClientsTab;
    private javax.swing.JPanel pnlDefendantForm;
    private javax.swing.JPanel pnlDefendantsTab;
    private javax.swing.JPanel pnlHeader;
    private javax.swing.JScrollPane scrClients;
    private javax.swing.JScrollPane scrDefendants;
    private javax.swing.JTabbedPane tbdParties;
    private javax.swing.JTable tblClients;
    private javax.swing.JTable tblDefendants;
    private javax.swing.JTextField txtClientAddress;
    private javax.swing.JTextField txtClientEmail;
    private javax.swing.JTextField txtClientIdNumber;
    private javax.swing.JTextField txtClientName;
    private javax.swing.JTextField txtClientPhone;
    private javax.swing.JTextField txtClientSearch;
    private javax.swing.JTextField txtDefAddress;
    private javax.swing.JTextField txtDefCaseInfo;
    private javax.swing.JTextField txtDefContact;
    private javax.swing.JTextField txtDefIdNumber;
    private javax.swing.JTextField txtDefName;
    // End of variables declaration//GEN-END:variables
}
