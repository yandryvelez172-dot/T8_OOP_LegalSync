package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalAssistant;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.Secretary;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * NetBeans JFrame Form managing law-firm staff accounts, 6-tier role assignments
 * (restricted to {@code DIRECTOR}), and personal password updates.
 *
 * @author CodeLex Team, ESPE
 */
public class FrmUsers extends javax.swing.JFrame {

    private static final long serialVersionUID = 1L;

    /**
     * Opening mode controlling whether {@code FrmUsers} shows both tabs or
     * removes the {@code JTabbedPane} to display a single dedicated view.
     */
    public enum ViewMode {
        ALL_TABS,
        USERS_ONLY,
        PASSWORD_ONLY
    }

    private final FrmLegalSync parentMenu;
    private final GuiStorageSession storageSession;
    private final LegalSyncService service;
    private final ViewMode viewMode;
    private DefaultTableModel usersTableModel;
    private char defaultEchoChar;
    private boolean canManage = false;
    private boolean formDirty = false;
    private boolean suppressDirtyTracking = false;

    public FrmUsers() {
        this(null, new GuiStorageSession(), ViewMode.ALL_TABS, 0);
    }

    public FrmUsers(FrmLegalSync parentMenu, GuiStorageSession storageSession, int initialTab) {
        this(parentMenu, storageSession, ViewMode.ALL_TABS, initialTab);
    }

    public FrmUsers(FrmLegalSync parentMenu, GuiStorageSession storageSession, ViewMode viewMode) {
        this(parentMenu, storageSession,
                viewMode != null ? viewMode : ViewMode.ALL_TABS,
                viewMode == ViewMode.PASSWORD_ONLY ? 1 : 0);
    }

    private FrmUsers(FrmLegalSync parentMenu, GuiStorageSession storageSession,
            ViewMode viewMode, int initialTab) {
        SwingTheme.installLookAndFeel();
        this.parentMenu = parentMenu;
        this.storageSession = storageSession;
        this.service = storageSession.getService();
        this.viewMode = (viewMode != null) ? viewMode : ViewMode.ALL_TABS;
        initComponents();
        configureForm(initialTab);
        refreshUsersData();
    }

    private void configureForm(int initialTab) {
        if (parentMenu != null) {
            parentMenu.installSecondaryNavigationBar(this, this::confirmCanLeave);
        }
        SwingTheme.applyExecutiveDarkTheme(this);
        SwingTheme.applyWindowIcon(this);
        defaultEchoChar = pwdCurrentPassword.getEchoChar();

        SwingTheme.stylePrimaryButton(btnSaveUser);
        SwingTheme.stylePrimaryButton(btnUpdatePassword);
        SwingTheme.styleSecondaryButton(btnBackToMenu);
        SwingTheme.styleSecondaryButton(btnChangeRoleOnly);
        SwingTheme.styleSecondaryButton(btnToggleActive);
        SwingTheme.styleSecondaryButton(btnClearUserForm);

        lblHeaderTitle.setForeground(SwingTheme.TEXT_PRIMARY);
        lblCurrentUserInfo.setForeground(SwingTheme.TEXT_PRIMARY);

        SwingTheme.updateConnectionBadge(
                lblConnectionBadge,
                storageSession.isCloudConnected(),
                storageSession.getConnectionBadgeText(),
                storageSession.getStatusDetail()
        );

        cmbRole.removeAllItems();
        for (Role role : Role.values()) {
            cmbRole.addItem(role.getDisplayName());
        }
        updateExtraDetailLabel();

        usersTableModel = SwingTheme.createNonEditableTableModel(
                "Nombre Completo", "Correo Institucional", "Rol",
                "Especialidad / Cargo", "Estado", "ID"
        );
        tblUsers.setModel(usersTableModel);
        SwingTheme.styleTable(tblUsers);
        SwingTheme.configureColumnWidths(
                tblUsers, new int[]{220, 240, 165, 235, 130, 0}, 0
        );
        SwingTheme.hideColumnInView(tblUsers, 5);

        User current = service.getCurrentUser();
        this.canManage = current != null && current.hasPermission(Permissible.PERMISSION_MANAGE_USERS);
        tbdUsers.setEnabledAt(0, canManage);
        setAdminControlsEnabled(canManage);
        syncTableActionButtons();

        tblUsers.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectedUserIntoForm();
                syncTableActionButtons();
            }
        });

        if (current != null) {
            String roleLabel = current.getRole() != null ? current.getRole().getDisplayName() : "N/A";
            lblCurrentUserInfo.setText("Usuario: " + current.getName()
                    + " (" + current.getEmail() + ") — Rol: " + roleLabel);
        }

        applyViewMode(initialTab);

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
        }, txtEmail, txtName, pwdUserPassword, txtExtraDetail,
                pwdCurrentPassword, pwdNewPassword, pwdConfirmPassword);
    }

    private boolean confirmCanLeave() {
        return !formDirty || SwingTheme.confirmDiscardUnsavedChanges(this);
    }

    private void applyViewMode(int initialTab) {
        if (viewMode == ViewMode.USERS_ONLY) {
            if (canManage) {
                showSinglePanelWithoutTabs(pnlUsersAdmin, "Gestión de Usuarios");
            } else {
                showSinglePanelWithoutTabs(pnlPasswordSecurity, "Cambiar Contraseña");
            }
        } else if (viewMode == ViewMode.PASSWORD_ONLY) {
            showSinglePanelWithoutTabs(pnlPasswordSecurity, "Cambiar Contraseña");
        } else {
            if (!canManage || initialTab == 1) {
                tbdUsers.setSelectedIndex(1);
            } else {
                tbdUsers.setSelectedIndex(0);
            }
        }
    }

    private void showSinglePanelWithoutTabs(javax.swing.JPanel targetPanel, String sectionTitle) {
        tbdUsers.removeAll();
        if (getContentPane().getLayout() instanceof javax.swing.GroupLayout groupLayout) {
            groupLayout.replace(tbdUsers, targetPanel);
        } else {
            getContentPane().remove(tbdUsers);
            getContentPane().add(targetPanel);
        }
        setTitle("LegalSync — " + sectionTitle);
        lblHeaderTitle.setText(sectionTitle);
        getContentPane().revalidate();
        getContentPane().repaint();
    }

    private void setAdminControlsEnabled(boolean enabled) {
        txtEmail.setEnabled(enabled);
        txtName.setEnabled(enabled);
        pwdUserPassword.setEnabled(enabled);
        cmbRole.setEnabled(enabled);
        txtExtraDetail.setEnabled(enabled);
        chkActive.setEnabled(enabled);
        btnSaveUser.setEnabled(enabled);
        btnClearUserForm.setEnabled(enabled);
    }

    private void syncTableActionButtons() {
        boolean hasSelection = canManage && tblUsers.getSelectedRow() >= 0;
        btnChangeRoleOnly.setEnabled(hasSelection);
        btnToggleActive.setEnabled(hasSelection);
    }

    private void loadSelectedUserIntoForm() {
        int viewRow = tblUsers.getSelectedRow();
        if (viewRow < 0) {
            return;
        }
        int modelRow = tblUsers.convertRowIndexToModel(viewRow);
        String email = String.valueOf(tblUsers.getModel().getValueAt(modelRow, 1));
        User selected = service.getAuthenticationService().findUserByEmail(email);
        if (selected != null) {
            suppressDirtyTracking = true;
            try {
                txtEmail.setText(selected.getEmail());
                txtName.setText(selected.getName());
                pwdUserPassword.setText("");
                if (selected.getRole() != null) {
                    cmbRole.setSelectedIndex(selected.getRole().ordinal());
                }
                txtExtraDetail.setText(extractRawExtra(selected));
                chkActive.setSelected(selected.isActive());
                formDirty = false;
            } finally {
                suppressDirtyTracking = false;
            }
        }
    }

    private void refreshUsersData() {
        usersTableModel.setRowCount(0);
        for (User u : service.getUsers()) {
            usersTableModel.addRow(new Object[]{
                u.getName(),
                u.getEmail(),
                u.getRole() != null ? u.getRole().getDisplayName() : "N/A",
                extractExtraDisplay(u),
                u.isActive() ? "ACTIVO" : "INACTIVO",
                u.getUserId()
            });
        }
        syncTableActionButtons();
    }

    private static String extractExtraDisplay(User user) {
        if (user instanceof Lawyer lawyer) {
            return "Matrícula: " + lawyer.getLicenseNumber();
        }
        if (user instanceof LegalAssistant assistant) {
            return "Unidad Judicial: " + assistant.getJudicialUnit();
        }
        if (user instanceof Secretary secretary) {
            return "Área: " + secretary.getOfficeArea();
        }
        return "N/A";
    }

    private static String extractRawExtra(User user) {
        if (user instanceof Lawyer lawyer) {
            return lawyer.getLicenseNumber();
        }
        if (user instanceof LegalAssistant assistant) {
            return assistant.getJudicialUnit();
        }
        if (user instanceof Secretary secretary) {
            return secretary.getOfficeArea();
        }
        return "";
    }

    private Role getSelectedRoleEnum() {
        int idx = cmbRole.getSelectedIndex();
        Role[] roles = Role.values();
        return (idx >= 0 && idx < roles.length) ? roles[idx] : Role.ASSOCIATE_LAWYER;
    }

    private void updateExtraDetailLabel() {
        Role role = getSelectedRoleEnum();
        if (role == Role.LEGAL_ASSISTANT) {
            lblExtraDetail.setText("Unidad Judicial:");
        } else if (role == Role.SECRETARY) {
            lblExtraDetail.setText("Área de oficina:");
        } else {
            lblExtraDetail.setText("Matrícula prof.:");
        }
    }

    private User requireSelectedTableUser() {
        int viewRow = tblUsers.getSelectedRow();
        if (viewRow < 0) {
            SwingTheme.showValidationWarning(this, "Seleccione un usuario en la tabla para continuar.");
            return null;
        }
        int modelRow = tblUsers.convertRowIndexToModel(viewRow);
        String email = String.valueOf(tblUsers.getModel().getValueAt(modelRow, 1));
        return service.getAuthenticationService().findUserByEmail(email);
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
     * Selects the user and role administration tab when permitted by RBAC and
     * focuses the institutional email field.
     */
    public void selectUsersManagementTab() {
        if (tbdUsers.getTabCount() > 0 && canManage) {
            tbdUsers.setSelectedIndex(0);
            SwingUtilities.invokeLater(() -> txtEmail.requestFocusInWindow());
        }
    }

    /**
     * Selects the personal password update tab and focuses the current password
     * field.
     */
    public void selectPasswordChangeTab() {
        if (tbdUsers.getTabCount() > 1) {
            tbdUsers.setSelectedIndex(1);
        }
        SwingUtilities.invokeLater(() -> pwdCurrentPassword.requestFocusInWindow());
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
        tbdUsers = new javax.swing.JTabbedPane();
        pnlUsersAdmin = new javax.swing.JPanel();
        pnlUserForm = new javax.swing.JPanel();
        lblUserEmail = new javax.swing.JLabel();
        txtEmail = new javax.swing.JTextField();
        lblUserName = new javax.swing.JLabel();
        txtName = new javax.swing.JTextField();
        lblUserPass = new javax.swing.JLabel();
        pwdUserPassword = new javax.swing.JPasswordField();
        lblUserRole = new javax.swing.JLabel();
        cmbRole = new javax.swing.JComboBox<>();
        lblExtraDetail = new javax.swing.JLabel();
        txtExtraDetail = new javax.swing.JTextField();
        chkActive = new javax.swing.JCheckBox();
        btnSaveUser = new javax.swing.JButton();
        btnChangeRoleOnly = new javax.swing.JButton();
        btnToggleActive = new javax.swing.JButton();
        btnClearUserForm = new javax.swing.JButton();
        scrUsers = new javax.swing.JScrollPane();
        tblUsers = new javax.swing.JTable();
        pnlPasswordSecurity = new javax.swing.JPanel();
        pnlPassCard = new javax.swing.JPanel();
        lblCurrentUserInfo = new javax.swing.JLabel();
        lblOldPass = new javax.swing.JLabel();
        pwdCurrentPassword = new javax.swing.JPasswordField();
        lblNewPass = new javax.swing.JLabel();
        pwdNewPassword = new javax.swing.JPasswordField();
        lblConfirmPass = new javax.swing.JLabel();
        pwdConfirmPassword = new javax.swing.JPasswordField();
        chkShowPasswords = new javax.swing.JCheckBox();
        btnUpdatePassword = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("LegalSync — Usuarios");
        setMinimumSize(new java.awt.Dimension(1020, 620));

        pnlHeader.setBackground(new java.awt.Color(35, 35, 35));

        lblHeaderTitle.setFont(new java.awt.Font("SansSerif", 1, 18)); // NOI18N
        lblHeaderTitle.setForeground(new java.awt.Color(237, 237, 237));
        lblHeaderTitle.setText("Usuarios y Seguridad");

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

        pnlUsersAdmin.setBackground(new java.awt.Color(28, 28, 30));

        pnlUserForm.setBackground(new java.awt.Color(38, 38, 41));
        pnlUserForm.setBorder(javax.swing.BorderFactory.createTitledBorder("Datos del Usuario"));

        lblUserEmail.setText("Correo institucional:");

        lblUserName.setText("Nombre completo:");

        lblUserPass.setText("Contraseña:");

        lblUserRole.setText("Rol:");

        cmbRole.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmbRoleActionPerformed(evt);
            }
        });

        lblExtraDetail.setText("Matrícula prof.:");

        chkActive.setSelected(true);
        chkActive.setText("Cuenta activa");

        btnSaveUser.setText("Guardar Usuario");
        btnSaveUser.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnSaveUserActionPerformed(evt);
            }
        });

        btnChangeRoleOnly.setText("Cambiar Rol");
        btnChangeRoleOnly.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnChangeRoleOnlyActionPerformed(evt);
            }
        });

        btnToggleActive.setText("Activar / Desactivar");
        btnToggleActive.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnToggleActiveActionPerformed(evt);
            }
        });

        btnClearUserForm.setText("Limpiar");
        btnClearUserForm.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnClearUserFormActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlUserFormLayout = new javax.swing.GroupLayout(pnlUserForm);
        pnlUserForm.setLayout(pnlUserFormLayout);
        pnlUserFormLayout.setHorizontalGroup(
            pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlUserFormLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addGroup(pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(pnlUserFormLayout.createSequentialGroup()
                        .addGroup(pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblUserEmail, javax.swing.GroupLayout.PREFERRED_SIZE, 135, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblUserPass, javax.swing.GroupLayout.PREFERRED_SIZE, 135, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblExtraDetail, javax.swing.GroupLayout.PREFERRED_SIZE, 135, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(8, 8, 8)
                        .addGroup(pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(txtEmail, javax.swing.GroupLayout.DEFAULT_SIZE, 280, Short.MAX_VALUE)
                            .addComponent(pwdUserPassword, javax.swing.GroupLayout.DEFAULT_SIZE, 280, Short.MAX_VALUE)
                            .addComponent(txtExtraDetail, javax.swing.GroupLayout.DEFAULT_SIZE, 280, Short.MAX_VALUE))
                        .addGap(20, 20, 20)
                        .addGroup(pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblUserName, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblUserRole, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(8, 8, 8)
                        .addGroup(pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(txtName, javax.swing.GroupLayout.DEFAULT_SIZE, 290, Short.MAX_VALUE)
                            .addComponent(cmbRole, 0, 290, Short.MAX_VALUE)
                            .addComponent(chkActive)))
                    .addGroup(pnlUserFormLayout.createSequentialGroup()
                        .addComponent(btnSaveUser)
                        .addGap(10, 10, 10)
                        .addComponent(btnChangeRoleOnly)
                        .addGap(10, 10, 10)
                        .addComponent(btnToggleActive)
                        .addGap(10, 10, 10)
                        .addComponent(btnClearUserForm)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 240, Short.MAX_VALUE)))
                .addGap(14, 14, 14))
        );
        pnlUserFormLayout.setVerticalGroup(
            pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlUserFormLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addGroup(pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblUserEmail)
                    .addComponent(txtEmail, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblUserName)
                    .addComponent(txtName, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblUserPass)
                    .addComponent(pwdUserPassword, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lblUserRole)
                    .addComponent(cmbRole, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblExtraDetail)
                    .addComponent(txtExtraDetail, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(chkActive))
                .addGap(12, 12, 12)
                .addGroup(pnlUserFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnSaveUser)
                    .addComponent(btnChangeRoleOnly)
                    .addComponent(btnToggleActive)
                    .addComponent(btnClearUserForm))
                .addGap(8, 8, 8))
        );

        tblUsers.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tblUsersMouseClicked(evt);
            }
        });
        scrUsers.setViewportView(tblUsers);

        javax.swing.GroupLayout pnlUsersAdminLayout = new javax.swing.GroupLayout(pnlUsersAdmin);
        pnlUsersAdmin.setLayout(pnlUsersAdminLayout);
        pnlUsersAdminLayout.setHorizontalGroup(
            pnlUsersAdminLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlUsersAdminLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(pnlUsersAdminLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlUserForm, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(scrUsers))
                .addGap(12, 12, 12))
        );
        pnlUsersAdminLayout.setVerticalGroup(
            pnlUsersAdminLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlUsersAdminLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addComponent(pnlUserForm, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(scrUsers, javax.swing.GroupLayout.DEFAULT_SIZE, 250, Short.MAX_VALUE)
                .addGap(10, 10, 10))
        );

        tbdUsers.addTab("Usuarios del Estudio", pnlUsersAdmin);

        pnlPasswordSecurity.setBackground(new java.awt.Color(28, 28, 30));

        pnlPassCard.setBackground(new java.awt.Color(38, 38, 41));
        pnlPassCard.setBorder(javax.swing.BorderFactory.createTitledBorder("Actualizar Contraseña Personal"));

        lblCurrentUserInfo.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        lblCurrentUserInfo.setText("Sesión activa");

        lblOldPass.setText("Contraseña actual:");

        lblNewPass.setText("Nueva contraseña (mín. 4):");

        lblConfirmPass.setText("Confirmar contraseña:");

        chkShowPasswords.setText("Mostrar contraseñas");
        chkShowPasswords.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chkShowPasswordsActionPerformed(evt);
            }
        });

        btnUpdatePassword.setText("Guardar Contraseña");
        btnUpdatePassword.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnUpdatePasswordActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlPassCardLayout = new javax.swing.GroupLayout(pnlPassCard);
        pnlPassCard.setLayout(pnlPassCardLayout);
        pnlPassCardLayout.setHorizontalGroup(
            pnlPassCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlPassCardLayout.createSequentialGroup()
                .addGap(22, 22, 22)
                .addGroup(pnlPassCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblCurrentUserInfo, javax.swing.GroupLayout.DEFAULT_SIZE, 610, Short.MAX_VALUE)
                    .addGroup(pnlPassCardLayout.createSequentialGroup()
                        .addGroup(pnlPassCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblOldPass, javax.swing.GroupLayout.PREFERRED_SIZE, 190, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblNewPass, javax.swing.GroupLayout.PREFERRED_SIZE, 190, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lblConfirmPass, javax.swing.GroupLayout.PREFERRED_SIZE, 190, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(12, 12, 12)
                        .addGroup(pnlPassCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(pwdCurrentPassword, javax.swing.GroupLayout.DEFAULT_SIZE, 408, Short.MAX_VALUE)
                            .addComponent(pwdNewPassword, javax.swing.GroupLayout.DEFAULT_SIZE, 408, Short.MAX_VALUE)
                            .addComponent(pwdConfirmPassword, javax.swing.GroupLayout.DEFAULT_SIZE, 408, Short.MAX_VALUE)
                            .addGroup(pnlPassCardLayout.createSequentialGroup()
                                .addComponent(chkShowPasswords)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(btnUpdatePassword)))))
                .addGap(22, 22, 22))
        );
        pnlPassCardLayout.setVerticalGroup(
            pnlPassCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlPassCardLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(lblCurrentUserInfo)
                .addGap(18, 18, 18)
                .addGroup(pnlPassCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblOldPass)
                    .addComponent(pwdCurrentPassword, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(12, 12, 12)
                .addGroup(pnlPassCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblNewPass)
                    .addComponent(pwdNewPassword, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(12, 12, 12)
                .addGroup(pnlPassCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblConfirmPass)
                    .addComponent(pwdConfirmPassword, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(16, 16, 16)
                .addGroup(pnlPassCardLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(chkShowPasswords)
                    .addComponent(btnUpdatePassword))
                .addGap(18, 18, 18))
        );

        javax.swing.GroupLayout pnlPasswordSecurityLayout = new javax.swing.GroupLayout(pnlPasswordSecurity);
        pnlPasswordSecurity.setLayout(pnlPasswordSecurityLayout);
        pnlPasswordSecurityLayout.setHorizontalGroup(
            pnlPasswordSecurityLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlPasswordSecurityLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(pnlPassCard, javax.swing.GroupLayout.PREFERRED_SIZE, 660, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        pnlPasswordSecurityLayout.setVerticalGroup(
            pnlPasswordSecurityLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlPasswordSecurityLayout.createSequentialGroup()
                .addGap(48, 48, 48)
                .addComponent(pnlPassCard, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        tbdUsers.addTab("Cambiar Contraseña", pnlPasswordSecurity);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(pnlHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(tbdUsers)
                .addGap(14, 14, 14))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(pnlHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(12, 12, 12)
                .addComponent(tbdUsers)
                .addGap(14, 14, 14))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void btnBackToMenuActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBackToMenuActionPerformed
        returnToMenu();
    }//GEN-LAST:event_btnBackToMenuActionPerformed

    private void cmbRoleActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmbRoleActionPerformed
        updateExtraDetailLabel();
    }//GEN-LAST:event_cmbRoleActionPerformed

    private void tblUsersMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tblUsersMouseClicked
        loadSelectedUserIntoForm();
        syncTableActionButtons();
    }//GEN-LAST:event_tblUsersMouseClicked

    private void btnSaveUserActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnSaveUserActionPerformed
        String email = txtEmail.getText().trim();
        String name = txtName.getText().trim();
        String pass = new String(pwdUserPassword.getPassword()).trim();
        Role role = getSelectedRoleEnum();
        String extra = txtExtraDetail.getText().trim();
        boolean active = chkActive.isSelected();

        if (email.isEmpty() || name.isEmpty()) {
            SwingTheme.showValidationWarning(this, "El correo institucional y el nombre completo son obligatorios.");
            return;
        }
        User existing = service.getAuthenticationService().findUserByEmail(email);
        if (existing == null && pass.isEmpty()) {
            SwingTheme.showValidationWarning(this, "Ingrese una contraseña inicial para la nueva cuenta.");
            pwdUserPassword.requestFocusInWindow();
            return;
        }

        try {
            User saved = service.getAuthenticationService()
                    .registerOrUpdateUser(name, email, pass, role, active, extra);
            refreshUsersData();
            suppressDirtyTracking = true;
            try {
                pwdUserPassword.setText("");
                formDirty = false;
            } finally {
                suppressDirtyTracking = false;
            }
            SwingTheme.showInfo(this, "Usuario guardado",
                    "Usuario '" + saved.getName() + "' guardado con rol: " + saved.getRole().getDisplayName());
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnSaveUserActionPerformed

    private void btnChangeRoleOnlyActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnChangeRoleOnlyActionPerformed
        User target = requireSelectedTableUser();
        if (target == null) {
            return;
        }
        JComboBox<String> combo = new JComboBox<>();
        for (Role r : Role.values()) {
            combo.addItem(r.getDisplayName());
        }
        if (target.getRole() != null) {
            combo.setSelectedIndex(target.getRole().ordinal());
        }
        int option = JOptionPane.showConfirmDialog(
                this, combo, "Asignar rol a " + target.getEmail(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE
        );
        if (option != JOptionPane.OK_OPTION) {
            return;
        }
        Role newRole = Role.values()[combo.getSelectedIndex()];
        try {
            User updated = service.getAuthenticationService().assignUserRole(target.getEmail(), newRole);
            refreshUsersData();
            SwingTheme.showInfo(this, "Rol actualizado",
                    "El usuario " + updated.getEmail() + " ahora tiene el rol: " + updated.getRole().getDisplayName());
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnChangeRoleOnlyActionPerformed

    private void btnToggleActiveActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnToggleActiveActionPerformed
        User target = requireSelectedTableUser();
        if (target == null) {
            return;
        }
        boolean nextActive = !target.isActive();
        String verb = nextActive ? "activar" : "desactivar";
        if (!SwingTheme.confirm(this, "Confirmar cambio de estado",
                "¿Desea " + verb + " la cuenta de " + target.getName() + " (" + target.getEmail() + ")?")) {
            return;
        }
        try {
            service.getAuthenticationService().setUserActiveStatus(target.getEmail(), nextActive);
            refreshUsersData();
            SwingTheme.showInfo(this, "Estado actualizado",
                    "La cuenta " + target.getEmail() + " fue " + (nextActive ? "activada." : "desactivada."));
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnToggleActiveActionPerformed

    private void btnClearUserFormActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnClearUserFormActionPerformed
        suppressDirtyTracking = true;
        try {
            txtEmail.setText("");
            txtName.setText("");
            pwdUserPassword.setText("");
            txtExtraDetail.setText("");
            chkActive.setSelected(true);
            tblUsers.clearSelection();
            syncTableActionButtons();
            formDirty = false;
        } finally {
            suppressDirtyTracking = false;
        }
        txtEmail.requestFocusInWindow();
    }//GEN-LAST:event_btnClearUserFormActionPerformed

    private void chkShowPasswordsActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chkShowPasswordsActionPerformed
        char echo = chkShowPasswords.isSelected() ? (char) 0 : defaultEchoChar;
        pwdCurrentPassword.setEchoChar(echo);
        pwdNewPassword.setEchoChar(echo);
        pwdConfirmPassword.setEchoChar(echo);
    }//GEN-LAST:event_chkShowPasswordsActionPerformed

    private void btnUpdatePasswordActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnUpdatePasswordActionPerformed
        String currentPass = new String(pwdCurrentPassword.getPassword());
        String newPass = new String(pwdNewPassword.getPassword()).trim();
        String confirmPass = new String(pwdConfirmPassword.getPassword()).trim();

        if (currentPass.isEmpty()) {
            SwingTheme.showValidationWarning(this, "Ingrese su contraseña actual.");
            return;
        }
        if (newPass.length() < 4) {
            SwingTheme.showValidationWarning(this, "La nueva contraseña debe tener al menos 4 caracteres.");
            return;
        }
        if (!newPass.equals(confirmPass)) {
            SwingTheme.showValidationWarning(this, "La confirmación no coincide con la nueva contraseña.");
            return;
        }
        try {
            service.changeCurrentUserPassword(currentPass, newPass);
            suppressDirtyTracking = true;
            try {
                pwdCurrentPassword.setText("");
                pwdNewPassword.setText("");
                pwdConfirmPassword.setText("");
                formDirty = false;
            } finally {
                suppressDirtyTracking = false;
            }
            SwingTheme.showInfo(this, "Contraseña actualizada",
                    "Su contraseña ha sido actualizada correctamente.");
        } catch (LegalSyncException ex) {
            SwingTheme.showError(this, ex);
        }
    }//GEN-LAST:event_btnUpdatePasswordActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnBackToMenu;
    private javax.swing.JButton btnChangeRoleOnly;
    private javax.swing.JButton btnClearUserForm;
    private javax.swing.JButton btnSaveUser;
    private javax.swing.JButton btnToggleActive;
    private javax.swing.JButton btnUpdatePassword;
    private javax.swing.JCheckBox chkActive;
    private javax.swing.JCheckBox chkShowPasswords;
    private javax.swing.JComboBox<String> cmbRole;
    private javax.swing.JLabel lblConfirmPass;
    private javax.swing.JLabel lblConnectionBadge;
    private javax.swing.JLabel lblCurrentUserInfo;
    private javax.swing.JLabel lblExtraDetail;
    private javax.swing.JLabel lblHeaderTitle;
    private javax.swing.JLabel lblNewPass;
    private javax.swing.JLabel lblOldPass;
    private javax.swing.JLabel lblUserEmail;
    private javax.swing.JLabel lblUserName;
    private javax.swing.JLabel lblUserPass;
    private javax.swing.JLabel lblUserRole;
    private javax.swing.JPanel pnlHeader;
    private javax.swing.JPanel pnlPassCard;
    private javax.swing.JPanel pnlPasswordSecurity;
    private javax.swing.JPanel pnlUserForm;
    private javax.swing.JPanel pnlUsersAdmin;
    private javax.swing.JPasswordField pwdConfirmPassword;
    private javax.swing.JPasswordField pwdCurrentPassword;
    private javax.swing.JPasswordField pwdNewPassword;
    private javax.swing.JPasswordField pwdUserPassword;
    private javax.swing.JScrollPane scrUsers;
    private javax.swing.JTabbedPane tbdUsers;
    private javax.swing.JTable tblUsers;
    private javax.swing.JTextField txtEmail;
    private javax.swing.JTextField txtExtraDetail;
    private javax.swing.JTextField txtName;
    // End of variables declaration//GEN-END:variables
}
