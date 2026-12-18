package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

/**
 * Executive NetBeans JFrame Form dashboard for LegalSync featuring a clean
 * top {@link javax.swing.JMenuBar}, role-aware visual RBAC enforcement via
 * {@link Permissible}, 4 flat dark KPI cards, and an upcoming schedule table
 * with semantic status pills.
 *
 * @author CodeLex Team, ESPE
 */
public class FrmLegalSync extends javax.swing.JFrame {

    private static final long serialVersionUID = 1L;

    private final GuiStorageSession storageSession;
    private LegalSyncService service;
    private DefaultTableModel upcomingTableModel;

    // Runtime-configured menu bar items (keeps Matisse .form untouched)
    private JMenu mnuHelp;
    private JMenuItem itmRefreshDashboard;
    private JMenuItem itmMongoConfig;
    private JMenuItem itmRegisterClient;
    private JMenuItem itmUpdateDefendants;
    private JMenuItem itmConsultDossier;
    private JMenuItem itmAssignLawyers;
    private JMenuItem itmAccountStatement;
    private JMenuItem itmBillingReport;
    private JMenuItem itmExportPdfReports;
    private JMenuItem itmQuickGuide;
    private JMenuItem itmAbout;

    public FrmLegalSync() {
        this(new GuiStorageSession(), null);
    }

    public FrmLegalSync(GuiStorageSession storageSession, User authenticatedUser) {
        SwingTheme.installLookAndFeel();
        this.storageSession = storageSession;
        this.service = storageSession.getService();
        if (authenticatedUser != null && this.service.getCurrentUser() == null) {
            this.service.setCurrentUser(authenticatedUser);
        }
        initComponents();
        configureForm();
        applyVisualRbac();
        refreshDashboard();
    }

    private void configureForm() {
        buildExtendedMenuBar();
        SwingTheme.applyExecutiveDarkTheme(this);
        SwingTheme.applyWindowIcon(this);

        SwingTheme.styleSecondaryButton(btnRefresh);
        SwingTheme.styleSecondaryButton(btnLogout);

        lblUserBanner.setForeground(SwingTheme.TEXT_PRIMARY);
        lblRoleScope.setForeground(SwingTheme.TEXT_SECONDARY);

        pnlKpiRow.setOpaque(false);
        SwingTheme.styleKpiCard(pnlKpiTotal, lblKpiTotalValue, lblKpiTotalTitle);
        SwingTheme.styleKpiCard(pnlKpiActive, lblKpiActiveValue, lblKpiActiveTitle);
        SwingTheme.styleKpiCard(pnlKpiPassive, lblKpiPassiveValue, lblKpiPassiveTitle);
        SwingTheme.styleKpiCard(pnlKpiDebt, lblKpiDebtValue, lblKpiDebtTitle);

        upcomingTableModel = SwingTheme.createNonEditableTableModel(
                "Fecha Objetivo", "Plazo", "Juicio", "Tipo",
                "Audiencia / Diligencia", "Responsable", "Estado", "ID"
        );
        tblUpcoming.setModel(upcomingTableModel);
        SwingTheme.styleTable(tblUpcoming);
        SwingTheme.configureColumnWidths(
                tblUpcoming, new int[]{105, 125, 140, 105, 255, 160, 140, 0}, 0
        );
        TableColumn statusCol = tblUpcoming.getColumnModel().getColumn(6);
        statusCol.setMinWidth(130);
        statusCol.setPreferredWidth(140);
        SwingTheme.hideColumnInView(tblUpcoming, 7);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                confirmExitApplication();
            }
        });
    }

    private void applyVisualRbac() {
        User user = service.getCurrentUser();
        String roleName = (user != null && user.getRole() != null)
                ? user.getRole().getDisplayName() : "Usuario";
        boolean canWrite = user != null && user.hasPermission(Permissible.PERMISSION_WRITE);
        boolean canManageUsers = user != null && user.hasPermission(Permissible.PERMISSION_MANAGE_USERS);
        boolean canViewAudit = user != null && user.hasPermission(Permissible.PERMISSION_VIEW_AUDIT);
        boolean canExport = user != null && user.hasPermission(Permissible.PERMISSION_EXPORT_REPORTS);

        setTitle("LegalSync — Panel Principal (" + roleName + ")");
        lblUserBanner.setText((user != null ? user.getName() + " — " + roleName : "Panel Principal")
                + (canWrite ? "" : "  ·  Solo lectura"));

        lblRoleScope.setText("Estudio Jurídico Torres Jiménez & Asociados — Panel de Gestión");

        SwingTheme.updateConnectionBadge(
                lblConnectionBadge,
                storageSession.isCloudConnected(),
                storageSession.getConnectionBadgeText(),
                storageSession.getStatusDetail()
        );

        boolean canRead = user == null || user.hasPermission(Permissible.PERMISSION_READ);
        String readOnlyTooltip = "Modo solo lectura: su rol no permite registrar ni modificar datos.";

        // Sistema (6 options)
        applyMenuItemRbac(itmRefreshDashboard, canRead, null);
        applyMenuItemRbac(itmUsers, canManageUsers,
                "Disponible únicamente para el Director Principal.");
        applyMenuItemRbac(itmChangePassword, user != null,
                "Inicie sesión con una cuenta activa para cambiar su contraseña.");
        applyMenuItemRbac(itmMongoConfig, canManageUsers,
                "Disponible únicamente para el Director Principal.");
        applyMenuItemRbac(itmLogout, true, null);
        applyMenuItemRbac(itmExit, true, null);

        // Clientes (3 options)
        applyMenuItemRbac(itmRegisterClient, canWrite, readOnlyTooltip);
        applyMenuItemRbac(itmClients, canRead, null);
        applyMenuItemRbac(itmUpdateDefendants, canWrite, readOnlyTooltip);

        // Expedientes (4 options)
        applyMenuItemRbac(itmCases, canWrite, readOnlyTooltip);
        applyMenuItemRbac(itmSearchCases, canRead, null);
        applyMenuItemRbac(itmConsultDossier, canRead, null);
        applyMenuItemRbac(itmAssignLawyers, canWrite, readOnlyTooltip);

        // Operaciones (4 options)
        applyMenuItemRbac(itmExpenses, canRead, null);
        applyMenuItemRbac(itmAccountStatement, canRead, null);
        applyMenuItemRbac(itmSchedule, canRead, null);
        applyMenuItemRbac(itmAttachments, canRead, null);

        // Reportes (4 options)
        String exportTooltip = "Su rol no dispone de permisos para generar o exportar reportes.";
        applyMenuItemRbac(itmReports, canExport, exportTooltip);
        applyMenuItemRbac(itmBillingReport, canExport, exportTooltip);
        applyMenuItemRbac(itmExportPdfReports, canExport, exportTooltip);
        applyMenuItemRbac(itmAuditLog, canViewAudit,
                "Disponible únicamente para Director Principal y Socios.");

        // Ayuda (2 options)
        applyMenuItemRbac(itmQuickGuide, true, null);
        applyMenuItemRbac(itmAbout, true, null);
    }

    private static void applyMenuItemRbac(JMenuItem item, boolean allowed, String deniedTooltip) {
        if (item == null) {
            return;
        }
        item.setEnabled(allowed);
        item.setToolTipText(allowed ? null : deniedTooltip);
    }

    /**
     * Populates the top {@link javax.swing.JMenuBar} at runtime with 23
     * functional {@link JMenuItem} options across 6 top-level menus without
     * altering any Matisse {@code .form} file.
     */
    private void buildExtendedMenuBar() {
        int shortcutMask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();

        // 1. Sistema (6 options)
        itmRefreshDashboard = new JMenuItem("Actualizar Panel");
        itmRefreshDashboard.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0));
        itmRefreshDashboard.addActionListener(evt -> refreshDashboard());

        itmUsers.setText("Usuarios y Roles");
        itmUsers.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_U, shortcutMask));
        itmChangePassword.setText("Cambiar Contraseña");
        itmChangePassword.setAccelerator(KeyStroke.getKeyStroke(
                KeyEvent.VK_P, shortcutMask | InputEvent.SHIFT_DOWN_MASK));

        itmMongoConfig = new JMenuItem("Conexión MongoDB");
        itmMongoConfig.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_M, shortcutMask));
        itmMongoConfig.addActionListener(evt -> openMongoConfigurationDialog());

        itmLogout.setText("Cerrar Sesión");
        itmLogout.setAccelerator(KeyStroke.getKeyStroke(
                KeyEvent.VK_L, shortcutMask | InputEvent.SHIFT_DOWN_MASK));
        itmExit.setText("Salir del Sistema");
        itmExit.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Q, shortcutMask));

        mnuSystem.setText("Sistema");
        mnuSystem.removeAll();
        mnuSystem.add(itmRefreshDashboard);
        mnuSystem.addSeparator();
        mnuSystem.add(itmUsers);
        mnuSystem.add(itmChangePassword);
        mnuSystem.add(itmMongoConfig);
        mnuSystem.addSeparator();
        mnuSystem.add(itmLogout);
        mnuSystem.add(itmExit);

        // 2. Clientes (3 options)
        itmRegisterClient = new JMenuItem("Nuevo Cliente");
        itmRegisterClient.setAccelerator(KeyStroke.getKeyStroke(
                KeyEvent.VK_C, shortcutMask | InputEvent.SHIFT_DOWN_MASK));
        itmRegisterClient.addActionListener(evt -> openRegisterNewClient());

        itmClients.setText("Gestionar Clientes");
        itmClients.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_K, shortcutMask));

        itmUpdateDefendants = new JMenuItem("Actualizar Demandados");
        itmUpdateDefendants.setAccelerator(KeyStroke.getKeyStroke(
                KeyEvent.VK_D, shortcutMask | InputEvent.SHIFT_DOWN_MASK));
        itmUpdateDefendants.addActionListener(evt -> openUpdateDefendants());

        mnuParties.setText("Clientes");
        mnuParties.removeAll();
        mnuParties.add(itmRegisterClient);
        mnuParties.add(itmClients);
        mnuParties.addSeparator();
        mnuParties.add(itmUpdateDefendants);

        // 3. Expedientes (4 options)
        itmCases.setText("Nuevo Expediente");
        itmCases.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_N, shortcutMask));
        itmSearchCases.setText("Buscar Expedientes");
        itmSearchCases.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F, shortcutMask));

        itmConsultDossier = new JMenuItem("Consultar Dossier");
        itmConsultDossier.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_D, shortcutMask));
        itmConsultDossier.addActionListener(evt -> openConsultDossier());

        itmAssignLawyers = new JMenuItem("Asignar Abogados");
        itmAssignLawyers.setAccelerator(KeyStroke.getKeyStroke(
                KeyEvent.VK_A, shortcutMask | InputEvent.SHIFT_DOWN_MASK));
        itmAssignLawyers.addActionListener(evt -> openAssignLawyers());

        mnuCases.setText("Expedientes");
        mnuCases.removeAll();
        mnuCases.add(itmCases);
        mnuCases.add(itmSearchCases);
        mnuCases.add(itmConsultDossier);
        mnuCases.addSeparator();
        mnuCases.add(itmAssignLawyers);

        // 4. Operaciones (4 options)
        itmExpenses.setText("Gastos y Deudas");
        itmExpenses.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_G, shortcutMask));

        itmAccountStatement = new JMenuItem("Estado de Cuenta");
        itmAccountStatement.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_E, shortcutMask));
        itmAccountStatement.addActionListener(evt -> openAccountStatement());

        itmSchedule.setText("Agenda y Plazos");
        itmSchedule.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_T, shortcutMask));
        itmAttachments.setText("Documentos y Evidencias");
        itmAttachments.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_J, shortcutMask));

        mnuOperations.setText("Operaciones");
        mnuOperations.removeAll();
        mnuOperations.add(itmExpenses);
        mnuOperations.add(itmAccountStatement);
        mnuOperations.addSeparator();
        mnuOperations.add(itmSchedule);
        mnuOperations.add(itmAttachments);

        // 5. Reportes (4 options)
        itmReports.setText("Reporte de Expedientes");
        itmReports.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_R, shortcutMask));

        itmBillingReport = new JMenuItem("Reporte de Facturación");
        itmBillingReport.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_B, shortcutMask));
        itmBillingReport.addActionListener(evt -> openGlobalBillingReport());

        itmExportPdfReports = new JMenuItem("Exportar PDF Oficial");
        itmExportPdfReports.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_P, shortcutMask));
        itmExportPdfReports.addActionListener(evt -> openExportPdfReports());

        itmAuditLog.setText("Bitácora de Auditoría");
        itmAuditLog.setAccelerator(KeyStroke.getKeyStroke(
                KeyEvent.VK_B, shortcutMask | InputEvent.SHIFT_DOWN_MASK));

        mnuReports.setText("Reportes");
        mnuReports.removeAll();
        mnuReports.add(itmReports);
        mnuReports.add(itmBillingReport);
        mnuReports.add(itmExportPdfReports);
        mnuReports.addSeparator();
        mnuReports.add(itmAuditLog);

        // 6. Ayuda (2 options)
        mnuHelp = new JMenu("Ayuda");
        itmQuickGuide = new JMenuItem("Guía Rápida");
        itmQuickGuide.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0));
        itmQuickGuide.addActionListener(evt -> showQuickGuideDialog());

        itmAbout = new JMenuItem("Acerca de LegalSync");
        itmAbout.addActionListener(evt -> showAboutDialog());

        mnuHelp.add(itmQuickGuide);
        mnuHelp.addSeparator();
        mnuHelp.add(itmAbout);
        mnbMain.add(mnuHelp);
    }

    public final void refreshDashboard() {
        applyVisualRbac();

        List<CaseFile> allCases = service.getCaseFiles();
        int activeCount = 0;
        int passiveCount = 0;
        double totalDebt = 0.0;
        for (CaseFile cf : allCases) {
            if (cf.getStatus() == CaseStatus.ACTIVE) {
                activeCount++;
            } else if (cf.getStatus() == CaseStatus.PASSIVE) {
                passiveCount++;
            }
            totalDebt += cf.calculateTotalDebt();
        }

        lblKpiTotalValue.setText(String.valueOf(allCases.size()));
        lblKpiActiveValue.setText(String.valueOf(activeCount));
        lblKpiPassiveValue.setText(String.valueOf(passiveCount));
        lblKpiDebtValue.setText(SwingTheme.formatCurrency(totalDebt));
        lblKpiDebtValue.setForeground(totalDebt > 0.005
                ? SwingTheme.STATE_DANGER_FG
                : SwingTheme.TEXT_PRIMARY);

        upcomingTableModel.setRowCount(0);
        for (Deadline dl : service.getAllScheduleDeadlines()) {
            CaseFile cf = service.findCaseById(dl.getCaseId());
            String docket = (cf != null) ? cf.getDocketNumber() : "N/A";
            int rem = dl.calculateRemainingDays();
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
            upcomingTableModel.addRow(new Object[]{
                dl.getTargetDate(),
                termText,
                docket,
                dl.getType() != null ? dl.getType().getDisplayName() : "N/A",
                dl.getDescription(),
                dl.getAssignedUser(),
                stateText,
                dl.getDeadlineId()
            });
        }
    }

    public void returnFromModule() {
        returnFromModule(null);
    }

    public void returnFromModule(javax.swing.JFrame currentModule) {
        refreshDashboard();
        if (currentModule != null) {
            SwingTheme.navigateTo(currentModule, this);
        } else {
            setVisible(true);
            toFront();
        }
    }

    public GuiStorageSession getStorageSession() {
        return storageSession;
    }

    /**
     * Installs a role-aware top {@link JMenuBar} on a secondary module window
     * so users can switch modules, open configuration/help, log out, or exit
     * directly without returning to the main menu first.
     *
     * @param moduleFrame secondary module frame
     * @param canLeaveCheck optional guard confirming unsaved-change discard before leaving
     */
    public void installSecondaryNavigationBar(javax.swing.JFrame moduleFrame, BooleanSupplier canLeaveCheck) {
        if (moduleFrame == null) {
            return;
        }
        moduleFrame.setJMenuBar(createSecondaryModuleMenuBar(moduleFrame, canLeaveCheck));
    }

    /**
     * Builds an RBAC-enforced {@link JMenuBar} bound to {@code currentModule},
     * checking {@code canLeaveCheck} before navigating, logging out, or exiting.
     *
     * @param currentModule active secondary module window
     * @param canLeaveCheck optional unsaved-changes guard
     * @return configured {@link JMenuBar}
     */
    public JMenuBar createSecondaryModuleMenuBar(javax.swing.JFrame currentModule, BooleanSupplier canLeaveCheck) {
        int shortcutMask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        User user = service.getCurrentUser();
        boolean canWrite = user != null && user.hasPermission(Permissible.PERMISSION_WRITE);
        boolean canManageUsers = user != null && user.hasPermission(Permissible.PERMISSION_MANAGE_USERS);
        boolean canViewAudit = user != null && user.hasPermission(Permissible.PERMISSION_VIEW_AUDIT);
        boolean canExport = user != null && user.hasPermission(Permissible.PERMISSION_EXPORT_REPORTS);
        boolean canRead = user == null || user.hasPermission(Permissible.PERMISSION_READ);

        String readOnlyTooltip = "Modo solo lectura: su rol no permite registrar ni modificar datos.";
        String directorTooltip = "Disponible únicamente para el Director Principal.";
        String exportTooltip = "Su rol no dispone de permisos para generar o exportar reportes.";

        JMenuBar bar = new JMenuBar();

        // 1. Sistema
        JMenu sysMenu = new JMenu("Sistema");
        addSecondaryMenuItem(sysMenu, "Panel Principal",
                KeyStroke.getKeyStroke(KeyEvent.VK_HOME, shortcutMask), canRead, null,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> returnFromModule(currentModule)));
        sysMenu.addSeparator();
        addSecondaryMenuItem(sysMenu, "Usuarios y Roles",
                KeyStroke.getKeyStroke(KeyEvent.VK_U, shortcutMask), canManageUsers, directorTooltip,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmUsers usersFrame = new FrmUsers(this, storageSession, 0);
                    SwingTheme.navigateTo(currentModule, usersFrame);
                    usersFrame.selectUsersManagementTab();
                }));
        addSecondaryMenuItem(sysMenu, "Cambiar Contraseña",
                KeyStroke.getKeyStroke(KeyEvent.VK_P, shortcutMask | InputEvent.SHIFT_DOWN_MASK), user != null,
                "Inicie sesión con una cuenta activa para cambiar su contraseña.",
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmUsers usersFrame = new FrmUsers(this, storageSession, 1);
                    SwingTheme.navigateTo(currentModule, usersFrame);
                    usersFrame.selectPasswordChangeTab();
                }));
        addSecondaryMenuItem(sysMenu, "Conexión MongoDB",
                KeyStroke.getKeyStroke(KeyEvent.VK_M, shortcutMask), canManageUsers, directorTooltip,
                () -> openMongoConfigurationDialog(currentModule));
        sysMenu.addSeparator();
        addSecondaryMenuItem(sysMenu, "Cerrar Sesión",
                KeyStroke.getKeyStroke(KeyEvent.VK_L, shortcutMask | InputEvent.SHIFT_DOWN_MASK), true, null,
                () -> {
                    if (canLeaveCheck == null || canLeaveCheck.getAsBoolean()) {
                        performLogout(currentModule);
                    }
                });
        addSecondaryMenuItem(sysMenu, "Salir del Sistema",
                KeyStroke.getKeyStroke(KeyEvent.VK_Q, shortcutMask), true, null,
                () -> {
                    if (canLeaveCheck == null || canLeaveCheck.getAsBoolean()) {
                        confirmExitApplication(currentModule);
                    }
                });
        bar.add(sysMenu);

        // 2. Clientes
        JMenu clientsMenu = new JMenu("Clientes");
        addSecondaryMenuItem(clientsMenu, "Nuevo Cliente",
                KeyStroke.getKeyStroke(KeyEvent.VK_C, shortcutMask | InputEvent.SHIFT_DOWN_MASK),
                canWrite, readOnlyTooltip,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmClients clientsFrame = new FrmClients(this, storageSession);
                    SwingTheme.navigateTo(currentModule, clientsFrame);
                    clientsFrame.openForNewClient();
                }));
        addSecondaryMenuItem(clientsMenu, "Gestionar Clientes",
                KeyStroke.getKeyStroke(KeyEvent.VK_K, shortcutMask), canRead, null,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmClients clientsFrame = new FrmClients(this, storageSession);
                    SwingTheme.navigateTo(currentModule, clientsFrame);
                    clientsFrame.openForClientSearch();
                }));
        clientsMenu.addSeparator();
        addSecondaryMenuItem(clientsMenu, "Actualizar Demandados",
                KeyStroke.getKeyStroke(KeyEvent.VK_D, shortcutMask | InputEvent.SHIFT_DOWN_MASK),
                canWrite, readOnlyTooltip,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmClients clientsFrame = new FrmClients(this, storageSession);
                    SwingTheme.navigateTo(currentModule, clientsFrame);
                    clientsFrame.openForDefendantManagement();
                }));
        bar.add(clientsMenu);

        // 3. Expedientes
        JMenu casesMenu = new JMenu("Expedientes");
        addSecondaryMenuItem(casesMenu, "Nuevo Expediente",
                KeyStroke.getKeyStroke(KeyEvent.VK_N, shortcutMask), canWrite, readOnlyTooltip,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmCases casesFrame = new FrmCases(this, storageSession, 0);
                    SwingTheme.navigateTo(currentModule, casesFrame);
                    casesFrame.openForCaseCreation();
                }));
        addSecondaryMenuItem(casesMenu, "Buscar Expedientes",
                KeyStroke.getKeyStroke(KeyEvent.VK_F, shortcutMask), canRead, null,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmCases casesFrame = new FrmCases(this, storageSession, 1);
                    SwingTheme.navigateTo(currentModule, casesFrame);
                    casesFrame.openForMultiCriteriaSearch();
                }));
        addSecondaryMenuItem(casesMenu, "Consultar Dossier",
                KeyStroke.getKeyStroke(KeyEvent.VK_D, shortcutMask), canRead, null,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmCases casesFrame = new FrmCases(this, storageSession, 1);
                    SwingTheme.navigateTo(currentModule, casesFrame);
                    casesFrame.openForDossierInspection();
                }));
        casesMenu.addSeparator();
        addSecondaryMenuItem(casesMenu, "Asignar Abogados",
                KeyStroke.getKeyStroke(KeyEvent.VK_A, shortcutMask | InputEvent.SHIFT_DOWN_MASK),
                canWrite, readOnlyTooltip,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmCases casesFrame = new FrmCases(this, storageSession, 0);
                    SwingTheme.navigateTo(currentModule, casesFrame);
                    casesFrame.openForLawyerAssignment();
                }));
        bar.add(casesMenu);

        // 4. Operaciones
        JMenu opsMenu = new JMenu("Operaciones");
        addSecondaryMenuItem(opsMenu, "Gastos y Deudas",
                KeyStroke.getKeyStroke(KeyEvent.VK_G, shortcutMask), canRead, null,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmExpenses expensesFrame = new FrmExpenses(this, storageSession);
                    SwingTheme.navigateTo(currentModule, expensesFrame);
                    expensesFrame.openForExpenseControl();
                }));
        addSecondaryMenuItem(opsMenu, "Estado de Cuenta",
                KeyStroke.getKeyStroke(KeyEvent.VK_E, shortcutMask), canRead, null,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmExpenses expensesFrame = new FrmExpenses(this, storageSession);
                    SwingTheme.navigateTo(currentModule, expensesFrame);
                    expensesFrame.openForAccountStatement();
                }));
        opsMenu.addSeparator();
        addSecondaryMenuItem(opsMenu, "Agenda y Plazos",
                KeyStroke.getKeyStroke(KeyEvent.VK_T, shortcutMask), canRead, null,
                () -> navigateFromSecondary(currentModule, canLeaveCheck,
                        () -> SwingTheme.navigateTo(currentModule, new FrmSchedule(this, storageSession))));
        addSecondaryMenuItem(opsMenu, "Documentos y Evidencias",
                KeyStroke.getKeyStroke(KeyEvent.VK_J, shortcutMask), canRead, null,
                () -> navigateFromSecondary(currentModule, canLeaveCheck,
                        () -> SwingTheme.navigateTo(currentModule, new FrmAttachments(this, storageSession))));
        bar.add(opsMenu);

        // 5. Reportes
        JMenu repMenu = new JMenu("Reportes");
        addSecondaryMenuItem(repMenu, "Reporte de Expedientes",
                KeyStroke.getKeyStroke(KeyEvent.VK_R, shortcutMask), canExport, exportTooltip,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmReportsAudit reportsFrame = new FrmReportsAudit(this, storageSession, 0);
                    SwingTheme.navigateTo(currentModule, reportsFrame);
                    reportsFrame.openCasesReportPreview();
                }));
        addSecondaryMenuItem(repMenu, "Reporte de Facturación",
                KeyStroke.getKeyStroke(KeyEvent.VK_B, shortcutMask), canExport, exportTooltip,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmReportsAudit reportsFrame = new FrmReportsAudit(this, storageSession, 0);
                    SwingTheme.navigateTo(currentModule, reportsFrame);
                    reportsFrame.openGlobalBillingReportPreview();
                }));
        addSecondaryMenuItem(repMenu, "Exportar PDF Oficial",
                KeyStroke.getKeyStroke(KeyEvent.VK_P, shortcutMask), canExport, exportTooltip,
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmReportsAudit reportsFrame = new FrmReportsAudit(this, storageSession, 0);
                    SwingTheme.navigateTo(currentModule, reportsFrame);
                    reportsFrame.openOfficialPdfExportTab();
                }));
        repMenu.addSeparator();
        addSecondaryMenuItem(repMenu, "Bitácora de Auditoría",
                KeyStroke.getKeyStroke(KeyEvent.VK_B, shortcutMask | InputEvent.SHIFT_DOWN_MASK),
                canViewAudit, "Disponible únicamente para Director Principal y Socios.",
                () -> navigateFromSecondary(currentModule, canLeaveCheck, () -> {
                    FrmReportsAudit reportsFrame = new FrmReportsAudit(this, storageSession, 1);
                    SwingTheme.navigateTo(currentModule, reportsFrame);
                    reportsFrame.openAuditLogTab();
                }));
        bar.add(repMenu);

        // 6. Ayuda
        JMenu helpMenu = new JMenu("Ayuda");
        addSecondaryMenuItem(helpMenu, "Guía Rápida",
                KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), true, null, this::showQuickGuideDialog);
        helpMenu.addSeparator();
        addSecondaryMenuItem(helpMenu, "Acerca de LegalSync", null, true, null, this::showAboutDialog);
        bar.add(helpMenu);

        return bar;
    }

    private static void addSecondaryMenuItem(JMenu menu, String text, KeyStroke accelerator,
            boolean allowed, String deniedTooltip, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        if (accelerator != null) {
            item.setAccelerator(accelerator);
        }
        applyMenuItemRbac(item, allowed, deniedTooltip);
        item.addActionListener(e -> action.run());
        menu.add(item);
    }

    private static void navigateFromSecondary(javax.swing.JFrame currentModule,
            BooleanSupplier canLeaveCheck, Runnable navigationAction) {
        if (canLeaveCheck == null || canLeaveCheck.getAsBoolean()) {
            navigationAction.run();
        }
    }

    private void openModuleFrame(javax.swing.JFrame childFrame) {
        SwingTheme.navigateTo(this, childFrame);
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
        lblUserBanner = new javax.swing.JLabel();
        lblRoleScope = new javax.swing.JLabel();
        lblConnectionBadge = new javax.swing.JLabel();
        btnRefresh = new javax.swing.JButton();
        btnLogout = new javax.swing.JButton();
        pnlKpiRow = new javax.swing.JPanel();
        pnlKpiTotal = new javax.swing.JPanel();
        lblKpiTotalValue = new javax.swing.JLabel();
        lblKpiTotalTitle = new javax.swing.JLabel();
        pnlKpiActive = new javax.swing.JPanel();
        lblKpiActiveValue = new javax.swing.JLabel();
        lblKpiActiveTitle = new javax.swing.JLabel();
        pnlKpiPassive = new javax.swing.JPanel();
        lblKpiPassiveValue = new javax.swing.JLabel();
        lblKpiPassiveTitle = new javax.swing.JLabel();
        pnlKpiDebt = new javax.swing.JPanel();
        lblKpiDebtValue = new javax.swing.JLabel();
        lblKpiDebtTitle = new javax.swing.JLabel();
        pnlUpcoming = new javax.swing.JPanel();
        scrUpcoming = new javax.swing.JScrollPane();
        tblUpcoming = new javax.swing.JTable();
        mnbMain = new javax.swing.JMenuBar();
        mnuSystem = new javax.swing.JMenu();
        itmUsers = new javax.swing.JMenuItem();
        itmChangePassword = new javax.swing.JMenuItem();
        itmLogout = new javax.swing.JMenuItem();
        itmExit = new javax.swing.JMenuItem();
        mnuParties = new javax.swing.JMenu();
        itmClients = new javax.swing.JMenuItem();
        mnuCases = new javax.swing.JMenu();
        itmCases = new javax.swing.JMenuItem();
        itmSearchCases = new javax.swing.JMenuItem();
        mnuOperations = new javax.swing.JMenu();
        itmExpenses = new javax.swing.JMenuItem();
        itmSchedule = new javax.swing.JMenuItem();
        itmAttachments = new javax.swing.JMenuItem();
        mnuReports = new javax.swing.JMenu();
        itmReports = new javax.swing.JMenuItem();
        itmAuditLog = new javax.swing.JMenuItem();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("LegalSync — Panel Principal");
        setMinimumSize(new java.awt.Dimension(1060, 650));

        pnlHeader.setBackground(new java.awt.Color(35, 35, 35));

        lblUserBanner.setFont(new java.awt.Font("SansSerif", 1, 18)); // NOI18N
        lblUserBanner.setForeground(new java.awt.Color(237, 237, 237));
        lblUserBanner.setText("LegalSync — Panel Principal");

        lblRoleScope.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblRoleScope.setForeground(new java.awt.Color(154, 154, 162));
        lblRoleScope.setText("Resumen de sesión activa");

        lblConnectionBadge.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        lblConnectionBadge.setForeground(new java.awt.Color(74, 222, 128));
        lblConnectionBadge.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        lblConnectionBadge.setText("● Conectado");

        btnRefresh.setText("Actualizar");
        btnRefresh.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRefreshActionPerformed(evt);
            }
        });

        btnLogout.setText("Cerrar Sesión");
        btnLogout.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnLogoutActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlHeaderLayout = new javax.swing.GroupLayout(pnlHeader);
        pnlHeader.setLayout(pnlHeaderLayout);
        pnlHeaderLayout.setHorizontalGroup(
            pnlHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlHeaderLayout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(pnlHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblUserBanner)
                    .addComponent(lblRoleScope))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 240, Short.MAX_VALUE)
                .addComponent(lblConnectionBadge, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(12, 12, 12)
                .addComponent(btnRefresh)
                .addGap(8, 8, 8)
                .addComponent(btnLogout)
                .addGap(20, 20, 20))
        );
        pnlHeaderLayout.setVerticalGroup(
            pnlHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlHeaderLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addGroup(pnlHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addGroup(pnlHeaderLayout.createSequentialGroup()
                        .addComponent(lblUserBanner)
                        .addGap(4, 4, 4)
                        .addComponent(lblRoleScope))
                    .addComponent(lblConnectionBadge)
                    .addComponent(btnRefresh)
                    .addComponent(btnLogout))
                .addGap(14, 14, 14))
        );

        pnlKpiRow.setLayout(new java.awt.GridLayout(1, 4, 14, 0));

        pnlKpiTotal.setBackground(new java.awt.Color(38, 38, 41));

        lblKpiTotalValue.setFont(new java.awt.Font("SansSerif", 1, 28)); // NOI18N
        lblKpiTotalValue.setForeground(new java.awt.Color(237, 237, 237));
        lblKpiTotalValue.setText("0");

        lblKpiTotalTitle.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblKpiTotalTitle.setForeground(new java.awt.Color(154, 154, 162));
        lblKpiTotalTitle.setText("Expedientes Totales");

        javax.swing.GroupLayout pnlKpiTotalLayout = new javax.swing.GroupLayout(pnlKpiTotal);
        pnlKpiTotal.setLayout(pnlKpiTotalLayout);
        pnlKpiTotalLayout.setHorizontalGroup(
            pnlKpiTotalLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlKpiTotalLayout.createSequentialGroup()
                .addGap(16, 16, 16)
                .addGroup(pnlKpiTotalLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblKpiTotalValue, javax.swing.GroupLayout.DEFAULT_SIZE, 200, Short.MAX_VALUE)
                    .addComponent(lblKpiTotalTitle, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(16, 16, 16))
        );
        pnlKpiTotalLayout.setVerticalGroup(
            pnlKpiTotalLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlKpiTotalLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(lblKpiTotalValue)
                .addGap(4, 4, 4)
                .addComponent(lblKpiTotalTitle)
                .addGap(14, 14, 14))
        );

        pnlKpiRow.add(pnlKpiTotal);

        pnlKpiActive.setBackground(new java.awt.Color(38, 38, 41));

        lblKpiActiveValue.setFont(new java.awt.Font("SansSerif", 1, 28)); // NOI18N
        lblKpiActiveValue.setForeground(new java.awt.Color(237, 237, 237));
        lblKpiActiveValue.setText("0");

        lblKpiActiveTitle.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblKpiActiveTitle.setForeground(new java.awt.Color(154, 154, 162));
        lblKpiActiveTitle.setText("Expedientes Activos");

        javax.swing.GroupLayout pnlKpiActiveLayout = new javax.swing.GroupLayout(pnlKpiActive);
        pnlKpiActive.setLayout(pnlKpiActiveLayout);
        pnlKpiActiveLayout.setHorizontalGroup(
            pnlKpiActiveLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlKpiActiveLayout.createSequentialGroup()
                .addGap(16, 16, 16)
                .addGroup(pnlKpiActiveLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblKpiActiveValue, javax.swing.GroupLayout.DEFAULT_SIZE, 200, Short.MAX_VALUE)
                    .addComponent(lblKpiActiveTitle, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(16, 16, 16))
        );
        pnlKpiActiveLayout.setVerticalGroup(
            pnlKpiActiveLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlKpiActiveLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(lblKpiActiveValue)
                .addGap(4, 4, 4)
                .addComponent(lblKpiActiveTitle)
                .addGap(14, 14, 14))
        );

        pnlKpiRow.add(pnlKpiActive);

        pnlKpiPassive.setBackground(new java.awt.Color(38, 38, 41));

        lblKpiPassiveValue.setFont(new java.awt.Font("SansSerif", 1, 28)); // NOI18N
        lblKpiPassiveValue.setForeground(new java.awt.Color(237, 237, 237));
        lblKpiPassiveValue.setText("0");

        lblKpiPassiveTitle.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblKpiPassiveTitle.setForeground(new java.awt.Color(154, 154, 162));
        lblKpiPassiveTitle.setText("Expedientes Pasivos");

        javax.swing.GroupLayout pnlKpiPassiveLayout = new javax.swing.GroupLayout(pnlKpiPassive);
        pnlKpiPassive.setLayout(pnlKpiPassiveLayout);
        pnlKpiPassiveLayout.setHorizontalGroup(
            pnlKpiPassiveLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlKpiPassiveLayout.createSequentialGroup()
                .addGap(16, 16, 16)
                .addGroup(pnlKpiPassiveLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblKpiPassiveValue, javax.swing.GroupLayout.DEFAULT_SIZE, 200, Short.MAX_VALUE)
                    .addComponent(lblKpiPassiveTitle, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(16, 16, 16))
        );
        pnlKpiPassiveLayout.setVerticalGroup(
            pnlKpiPassiveLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlKpiPassiveLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(lblKpiPassiveValue)
                .addGap(4, 4, 4)
                .addComponent(lblKpiPassiveTitle)
                .addGap(14, 14, 14))
        );

        pnlKpiRow.add(pnlKpiPassive);

        pnlKpiDebt.setBackground(new java.awt.Color(38, 38, 41));

        lblKpiDebtValue.setFont(new java.awt.Font("SansSerif", 1, 28)); // NOI18N
        lblKpiDebtValue.setForeground(new java.awt.Color(237, 237, 237));
        lblKpiDebtValue.setText("$0.00");

        lblKpiDebtTitle.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblKpiDebtTitle.setForeground(new java.awt.Color(154, 154, 162));
        lblKpiDebtTitle.setText("Deuda Pendiente");

        javax.swing.GroupLayout pnlKpiDebtLayout = new javax.swing.GroupLayout(pnlKpiDebt);
        pnlKpiDebt.setLayout(pnlKpiDebtLayout);
        pnlKpiDebtLayout.setHorizontalGroup(
            pnlKpiDebtLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlKpiDebtLayout.createSequentialGroup()
                .addGap(16, 16, 16)
                .addGroup(pnlKpiDebtLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblKpiDebtValue, javax.swing.GroupLayout.DEFAULT_SIZE, 200, Short.MAX_VALUE)
                    .addComponent(lblKpiDebtTitle, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(16, 16, 16))
        );
        pnlKpiDebtLayout.setVerticalGroup(
            pnlKpiDebtLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlKpiDebtLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(lblKpiDebtValue)
                .addGap(4, 4, 4)
                .addComponent(lblKpiDebtTitle)
                .addGap(14, 14, 14))
        );

        pnlKpiRow.add(pnlKpiDebt);

        pnlUpcoming.setBackground(new java.awt.Color(38, 38, 41));
        pnlUpcoming.setBorder(javax.swing.BorderFactory.createTitledBorder("Próximas Audiencias y Plazos"));

        scrUpcoming.setViewportView(tblUpcoming);

        javax.swing.GroupLayout pnlUpcomingLayout = new javax.swing.GroupLayout(pnlUpcoming);
        pnlUpcoming.setLayout(pnlUpcomingLayout);
        pnlUpcomingLayout.setHorizontalGroup(
            pnlUpcomingLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlUpcomingLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addComponent(scrUpcoming)
                .addGap(12, 12, 12))
        );
        pnlUpcomingLayout.setVerticalGroup(
            pnlUpcomingLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlUpcomingLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addComponent(scrUpcoming, javax.swing.GroupLayout.DEFAULT_SIZE, 340, Short.MAX_VALUE)
                .addGap(10, 10, 10))
        );

        mnuSystem.setText("Sistema");

        itmUsers.setText("Gestión de Usuarios");
        itmUsers.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmUsersActionPerformed(evt);
            }
        });
        mnuSystem.add(itmUsers);

        itmChangePassword.setText("Cambiar Contraseña");
        itmChangePassword.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmChangePasswordActionPerformed(evt);
            }
        });
        mnuSystem.add(itmChangePassword);

        itmLogout.setText("Cerrar Sesión");
        itmLogout.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmLogoutActionPerformed(evt);
            }
        });
        mnuSystem.add(itmLogout);

        itmExit.setText("Salir");
        itmExit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmExitActionPerformed(evt);
            }
        });
        mnuSystem.add(itmExit);

        mnbMain.add(mnuSystem);

        mnuParties.setText("Clientes");

        itmClients.setText("Clientes y Demandados");
        itmClients.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmClientsActionPerformed(evt);
            }
        });
        mnuParties.add(itmClients);

        mnbMain.add(mnuParties);

        mnuCases.setText("Expedientes");

        itmCases.setText("Gestión de Expedientes");
        itmCases.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmCasesActionPerformed(evt);
            }
        });
        mnuCases.add(itmCases);

        itmSearchCases.setText("Consulta y Búsqueda");
        itmSearchCases.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmSearchCasesActionPerformed(evt);
            }
        });
        mnuCases.add(itmSearchCases);

        mnbMain.add(mnuCases);

        mnuOperations.setText("Operaciones");

        itmExpenses.setText("Gastos y Facturación");
        itmExpenses.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmExpensesActionPerformed(evt);
            }
        });
        mnuOperations.add(itmExpenses);

        itmSchedule.setText("Agenda");
        itmSchedule.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmScheduleActionPerformed(evt);
            }
        });
        mnuOperations.add(itmSchedule);

        itmAttachments.setText("Documentos y Evidencias");
        itmAttachments.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmAttachmentsActionPerformed(evt);
            }
        });
        mnuOperations.add(itmAttachments);

        mnbMain.add(mnuOperations);

        mnuReports.setText("Reportes");

        itmReports.setText("Reportes Oficiales");
        itmReports.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmReportsActionPerformed(evt);
            }
        });
        mnuReports.add(itmReports);

        itmAuditLog.setText("Bitácora de Auditoría");
        itmAuditLog.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmAuditLogActionPerformed(evt);
            }
        });
        mnuReports.add(itmAuditLog);

        mnbMain.add(mnuReports);

        setJMenuBar(mnbMain);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(pnlHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlKpiRow, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(pnlUpcoming, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(18, 18, 18))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(pnlHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(16, 16, 16)
                .addComponent(pnlKpiRow, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(14, 14, 14)
                .addComponent(pnlUpcoming, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(16, 16, 16))
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void itmUsersActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmUsersActionPerformed
        FrmUsers usersFrame = new FrmUsers(this, storageSession, 0);
        openModuleFrame(usersFrame);
        usersFrame.selectUsersManagementTab();
    }//GEN-LAST:event_itmUsersActionPerformed

    private void itmChangePasswordActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmChangePasswordActionPerformed
        FrmUsers usersFrame = new FrmUsers(this, storageSession, 1);
        openModuleFrame(usersFrame);
        usersFrame.selectPasswordChangeTab();
    }//GEN-LAST:event_itmChangePasswordActionPerformed

    private void itmLogoutActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmLogoutActionPerformed
        performLogout();
    }//GEN-LAST:event_itmLogoutActionPerformed

    private void itmExitActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmExitActionPerformed
        confirmExitApplication();
    }//GEN-LAST:event_itmExitActionPerformed

    private void itmClientsActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmClientsActionPerformed
        FrmClients clientsFrame = new FrmClients(this, storageSession);
        openModuleFrame(clientsFrame);
        clientsFrame.openForClientSearch();
    }//GEN-LAST:event_itmClientsActionPerformed

    private void itmCasesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmCasesActionPerformed
        FrmCases casesFrame = new FrmCases(this, storageSession, 0);
        openModuleFrame(casesFrame);
        casesFrame.openForCaseCreation();
    }//GEN-LAST:event_itmCasesActionPerformed

    private void itmSearchCasesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmSearchCasesActionPerformed
        FrmCases casesFrame = new FrmCases(this, storageSession, 1);
        openModuleFrame(casesFrame);
        casesFrame.openForMultiCriteriaSearch();
    }//GEN-LAST:event_itmSearchCasesActionPerformed

    private void itmExpensesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmExpensesActionPerformed
        FrmExpenses expensesFrame = new FrmExpenses(this, storageSession);
        openModuleFrame(expensesFrame);
        expensesFrame.openForExpenseControl();
    }//GEN-LAST:event_itmExpensesActionPerformed

    private void itmScheduleActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmScheduleActionPerformed
        openModuleFrame(new FrmSchedule(this, storageSession));
    }//GEN-LAST:event_itmScheduleActionPerformed

    private void itmAttachmentsActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmAttachmentsActionPerformed
        openModuleFrame(new FrmAttachments(this, storageSession));
    }//GEN-LAST:event_itmAttachmentsActionPerformed

    private void itmReportsActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmReportsActionPerformed
        FrmReportsAudit reportsFrame = new FrmReportsAudit(this, storageSession, 0);
        openModuleFrame(reportsFrame);
        reportsFrame.openCasesReportPreview();
    }//GEN-LAST:event_itmReportsActionPerformed

    private void itmAuditLogActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmAuditLogActionPerformed
        FrmReportsAudit reportsFrame = new FrmReportsAudit(this, storageSession, 1);
        openModuleFrame(reportsFrame);
        reportsFrame.openAuditLogTab();
    }//GEN-LAST:event_itmAuditLogActionPerformed

    private void btnRefreshActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRefreshActionPerformed
        refreshDashboard();
    }//GEN-LAST:event_btnRefreshActionPerformed

    private void btnLogoutActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLogoutActionPerformed
        performLogout();
    }//GEN-LAST:event_btnLogoutActionPerformed

    private void performLogout() {
        performLogout(this);
    }

    private void performLogout(javax.swing.JFrame sourceFrame) {
        javax.swing.JFrame anchor = (sourceFrame != null) ? sourceFrame : this;
        Object[] options = {"Cerrar sesión", "Cancelar"};
        int choice = JOptionPane.showOptionDialog(
                anchor,
                "¿Desea cerrar la sesión actual y regresar a la pantalla de inicio de sesión?",
                "Cerrar sesión",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[1]
        );
        if (choice != 0) {
            return;
        }
        try {
            service.logout();
        } catch (PersistenceException ex) {
            SwingTheme.showError(anchor, ex);
        }
        FrmLogin loginFrame = new FrmLogin(storageSession);
        loginFrame.setVisible(true);
        if (sourceFrame != null && sourceFrame != this) {
            sourceFrame.dispose();
        }
        dispose();
    }

    private void openMongoConfigurationDialog() {
        openMongoConfigurationDialog(this);
    }

    private void openMongoConfigurationDialog(javax.swing.JFrame anchorFrame) {
        javax.swing.JFrame anchor = (anchorFrame != null) ? anchorFrame : this;
        if (DlgMongoConfig.showDialog(anchor)) {
            User activeUser = service.getCurrentUser();
            storageSession.initializeStorageBackend();
            this.service = storageSession.getService();
            if (activeUser != null) {
                User reloaded = this.service.getAuthenticationService()
                        .findUserByEmail(activeUser.getEmail());
                this.service.setCurrentUser(
                        reloaded != null && reloaded.isActive() ? reloaded : activeUser
                );
            }
            refreshDashboard();
            SwingTheme.showInfo(
                    anchor,
                    "Conexión MongoDB actualizada",
                    "La configuración de MongoDB Atlas fue guardada y sincronizada con la sesión actual."
            );
        }
    }

    private void openRegisterNewClient() {
        FrmClients clientsFrame = new FrmClients(this, storageSession);
        openModuleFrame(clientsFrame);
        clientsFrame.openForNewClient();
    }

    private void openUpdateDefendants() {
        FrmClients clientsFrame = new FrmClients(this, storageSession);
        openModuleFrame(clientsFrame);
        clientsFrame.openForDefendantManagement();
    }

    private void openConsultDossier() {
        FrmCases casesFrame = new FrmCases(this, storageSession, 1);
        openModuleFrame(casesFrame);
        casesFrame.openForDossierInspection();
    }

    private void openAssignLawyers() {
        FrmCases casesFrame = new FrmCases(this, storageSession, 0);
        openModuleFrame(casesFrame);
        casesFrame.openForLawyerAssignment();
    }

    private void openAccountStatement() {
        FrmExpenses expensesFrame = new FrmExpenses(this, storageSession);
        openModuleFrame(expensesFrame);
        expensesFrame.openForAccountStatement();
    }

    private void openGlobalBillingReport() {
        FrmReportsAudit reportsFrame = new FrmReportsAudit(this, storageSession, 0);
        openModuleFrame(reportsFrame);
        reportsFrame.openGlobalBillingReportPreview();
    }

    private void openExportPdfReports() {
        FrmReportsAudit reportsFrame = new FrmReportsAudit(this, storageSession, 0);
        openModuleFrame(reportsFrame);
        reportsFrame.openOfficialPdfExportTab();
    }

    private void showQuickGuideDialog() {
        JDialog dialog = new JDialog(this, "Guía Rápida de Uso — LegalSync", true);
        SwingTheme.applyWindowIcon(dialog);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(SwingTheme.BG_MAIN);
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.setBackground(SwingTheme.BG_HEADER);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, SwingTheme.GOLD_ACCENT),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)
        ));
        JLabel lblTitle = new JLabel("Guía Rápida de Uso de LegalSync");
        lblTitle.setFont(SwingTheme.FONT_TITLE);
        lblTitle.setForeground(SwingTheme.GOLD_ACCENT);
        JLabel lblSubtitle = new JLabel(
                "Flujo operativo recomendado y matriz de permisos por rol (RBAC)"
        );
        lblSubtitle.setFont(SwingTheme.FONT_SMALL);
        lblSubtitle.setForeground(SwingTheme.TEXT_SECONDARY);
        header.add(lblTitle, BorderLayout.NORTH);
        header.add(lblSubtitle, BorderLayout.CENTER);
        root.add(header, BorderLayout.NORTH);

        User current = service.getCurrentUser();
        String activeRoleSummary = (current != null && current.getRole() != null)
                ? current.getName() + " (" + current.getRole().getDisplayName() + ")\n"
                  + "  Permisos activos: " + current.getRoleCapabilitiesSummary()
                : "Sin usuario autenticado en sesión.";

        String guideText = """
                FLUJO OPERATIVO RECOMENDADO
                1. Clientes y Demandados:
                   • Registre al cliente verificando su cédula o RUC y actualice los datos de la contraparte (demandado) vinculada a cada proceso.
                2. Expedientes Judiciales:
                   • Cree el expediente asignando código de juicio, categoría legal, prioridad, estado procesal (ACTIVO o PASIVO) y uno o varios abogados responsables.
                   • Utilice el Buscador Multicriterio para filtrar procesos y consultar su Ficha Integral (Dossier).
                3. Operaciones del Caso:
                   • Gastos y Estado de Cuenta: registre honorarios/gastos y pagos; el sistema recalcula automáticamente la deuda pendiente por expediente.
                   • Agenda Cronológica: programe audiencias o plazos procesales y marque las diligencias completadas.
                   • Documentos y Evidencias: vincule y verifique rutas locales de escritos, anexos y pruebas.
                4. Reportes Oficiales y Auditoría:
                   • Genere vistas previas y exporte reportes consolidados en CSV (UTF-8) o PDF oficial, y consulte la bitácora cronológica de auditoría.

                ROLES Y PERMISOS DEL ESTUDIO (RBAC)
                • Director Principal: acceso total al sistema, gestión de usuarios/roles y bitácora de auditoría.
                • Socio: gestión operativa completa, emisión de disposiciones, reportes CSV/PDF y auditoría.
                • Abogado Asociado / Abogado Junior: gestión de clientes, expedientes, asignación de abogados, agenda, gastos, adjuntos y reportes.
                • Asistente Legal: apoyo operativo en clientes, expedientes, actualización de tareas, gastos, documentos/evidencias y exportación de reportes.
                • Secretaria: perfil estricto de solo lectura para consulta de clientes, expedientes, estados de cuenta, agenda y exportación de reportes.

                SESIÓN ACTUAL
                •\s""" + activeRoleSummary;

        JTextArea txtGuide = new JTextArea(guideText);
        txtGuide.setEditable(false);
        txtGuide.setLineWrap(true);
        txtGuide.setWrapStyleWord(true);
        txtGuide.setFont(SwingTheme.FONT_BODY);
        txtGuide.setBackground(SwingTheme.BG_CARD);
        txtGuide.setForeground(SwingTheme.TEXT_PRIMARY);
        txtGuide.setCaretPosition(0);
        txtGuide.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JScrollPane scrollPane = new JScrollPane(txtGuide);
        scrollPane.setBorder(BorderFactory.createLineBorder(SwingTheme.BORDER_SUBTLE, 1));
        scrollPane.getViewport().setBackground(SwingTheme.BG_CARD);
        scrollPane.setPreferredSize(new Dimension(650, 380));
        root.add(scrollPane, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        JButton btnClose = SwingTheme.createPrimaryButton("Entendido");
        btnClose.addActionListener(e -> dialog.dispose());
        footer.add(btnClose);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(btnClose);
        dialog.getRootPane().registerKeyboardAction(
                e -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW
        );
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void showAboutDialog() {
        JDialog dialog = new JDialog(this, "Acerca de LegalSync", true);
        SwingTheme.applyWindowIcon(dialog);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setResizable(false);

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(SwingTheme.BG_MAIN);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        Color brandBg = SwingTheme.getLogoBackgroundColor(storageSession.getBaseDirectory());
        JPanel brandBanner = new JPanel(new BorderLayout(16, 0));
        brandBanner.setBackground(brandBg);
        brandBanner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, SwingTheme.GOLD_ACCENT),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));

        ImageIcon logoIcon = SwingTheme.loadCroppedLogoIcon(storageSession.getBaseDirectory(), 96, 96);
        JLabel lblLogo = new JLabel();
        lblLogo.setHorizontalAlignment(SwingConstants.CENTER);
        if (logoIcon != null) {
            lblLogo.setIcon(logoIcon);
        } else {
            lblLogo.setText("TJA");
            lblLogo.setFont(SwingTheme.FONT_BRAND);
            lblLogo.setForeground(SwingTheme.GOLD_ACCENT);
        }
        brandBanner.add(lblLogo, BorderLayout.WEST);

        JPanel titleBox = new JPanel(new GridBagLayout());
        titleBox.setOpaque(false);
        GridBagConstraints tgbc = new GridBagConstraints();
        tgbc.gridx = 0;
        tgbc.weightx = 1.0;
        tgbc.fill = GridBagConstraints.HORIZONTAL;
        tgbc.anchor = GridBagConstraints.WEST;

        JLabel lblAppTitle = new JLabel("LegalSync — Versión 2.0");
        lblAppTitle.setFont(SwingTheme.FONT_TITLE);
        lblAppTitle.setForeground(SwingTheme.GOLD_ACCENT);
        tgbc.gridy = 0;
        tgbc.insets = new Insets(0, 0, 4, 0);
        titleBox.add(lblAppTitle, tgbc);

        JLabel lblAppDesc = new JLabel("Sistema Integral de Gestión de Expedientes Judiciales, Facturación y Agenda");
        lblAppDesc.setFont(SwingTheme.FONT_BODY);
        lblAppDesc.setForeground(SwingTheme.TEXT_PRIMARY);
        tgbc.gridy = 1;
        tgbc.insets = new Insets(0, 0, 4, 0);
        titleBox.add(lblAppDesc, tgbc);

        JLabel lblFirm = new JLabel("Estudio Jurídico Torres Jiménez & Asociados");
        lblFirm.setFont(SwingTheme.FONT_BOLD);
        lblFirm.setForeground(SwingTheme.TEXT_SECONDARY);
        tgbc.gridy = 2;
        tgbc.insets = new Insets(0, 0, 0, 0);
        titleBox.add(lblFirm, tgbc);

        brandBanner.add(titleBox, BorderLayout.CENTER);
        root.add(brandBanner, BorderLayout.NORTH);

        JPanel infoCard = new JPanel(new GridBagLayout());
        infoCard.setBackground(SwingTheme.BG_CARD);
        infoCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(SwingTheme.BORDER_SUBTLE, 1),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));

        addAboutDetailRow(infoCard, 0, "Organización cliente:",
                "Estudio Jurídico Torres Jiménez & Asociados");
        addAboutDetailRow(infoCard, 1, "Universidad:",
                "Universidad de las Fuerzas Armadas ESPE");
        addAboutDetailRow(infoCard, 2, "Asignatura:",
                "Programación Orientada a Objetos (NRC 36862)");
        addAboutDetailRow(infoCard, 3, "Equipo ESPE (CodeLex):",
                "Torres Ostin · Ulcuango Josselyn · Unda Mateo · Velez Yandry");
        addAboutDetailRow(infoCard, 4, "Arquitectura y entorno:",
                "Java SE 24 · Java Swing (Palette A) · Apache NetBeans Ant · MongoDB Atlas");
        addAboutDetailRow(infoCard, 5, "Estado de conexión:",
                storageSession.getStatusDetail());

        root.add(infoCard, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        JButton btnClose = SwingTheme.createPrimaryButton("Cerrar");
        btnClose.addActionListener(e -> dialog.dispose());
        footer.add(btnClose);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(btnClose);
        dialog.getRootPane().registerKeyboardAction(
                e -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW
        );
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private static void addAboutDetailRow(JPanel container, int row, String label, String value) {
        GridBagConstraints gbcKey = new GridBagConstraints();
        gbcKey.gridx = 0;
        gbcKey.gridy = row;
        gbcKey.anchor = GridBagConstraints.NORTHWEST;
        gbcKey.insets = new Insets(5, 2, 5, 14);
        JLabel lblKey = new JLabel(label);
        lblKey.setFont(SwingTheme.FONT_BOLD);
        lblKey.setForeground(SwingTheme.GOLD_ACCENT);
        container.add(lblKey, gbcKey);

        GridBagConstraints gbcVal = new GridBagConstraints();
        gbcVal.gridx = 1;
        gbcVal.gridy = row;
        gbcVal.weightx = 1.0;
        gbcVal.fill = GridBagConstraints.HORIZONTAL;
        gbcVal.anchor = GridBagConstraints.NORTHWEST;
        gbcVal.insets = new Insets(5, 0, 5, 2);
        String safeValue = (value != null ? value : "N/A")
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
        JLabel lblVal = new JLabel("<html><div style='width:380px;'>" + safeValue + "</div></html>");
        lblVal.setFont(SwingTheme.FONT_BODY);
        lblVal.setForeground(SwingTheme.TEXT_PRIMARY);
        container.add(lblVal, gbcVal);
    }

    private void confirmExitApplication() {
        confirmExitApplication(this);
    }

    private void confirmExitApplication(javax.swing.JFrame sourceFrame) {
        javax.swing.JFrame anchor = (sourceFrame != null) ? sourceFrame : this;
        if (SwingTheme.confirm(anchor, "Salir del Sistema",
                "¿Desea cerrar la aplicación LegalSync?")) {
            try {
                service.logout();
            } catch (PersistenceException ignored) {
                // Best-effort logout audit before shutdown
            }
            storageSession.close();
            if (sourceFrame != null && sourceFrame != this) {
                sourceFrame.dispose();
            }
            dispose();
            System.exit(0);
        }
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnLogout;
    private javax.swing.JButton btnRefresh;
    private javax.swing.JMenuItem itmAttachments;
    private javax.swing.JMenuItem itmAuditLog;
    private javax.swing.JMenuItem itmCases;
    private javax.swing.JMenuItem itmChangePassword;
    private javax.swing.JMenuItem itmClients;
    private javax.swing.JMenuItem itmExit;
    private javax.swing.JMenuItem itmExpenses;
    private javax.swing.JMenuItem itmLogout;
    private javax.swing.JMenuItem itmReports;
    private javax.swing.JMenuItem itmSchedule;
    private javax.swing.JMenuItem itmSearchCases;
    private javax.swing.JMenuItem itmUsers;
    private javax.swing.JLabel lblConnectionBadge;
    private javax.swing.JLabel lblKpiActiveTitle;
    private javax.swing.JLabel lblKpiActiveValue;
    private javax.swing.JLabel lblKpiDebtTitle;
    private javax.swing.JLabel lblKpiDebtValue;
    private javax.swing.JLabel lblKpiPassiveTitle;
    private javax.swing.JLabel lblKpiPassiveValue;
    private javax.swing.JLabel lblKpiTotalTitle;
    private javax.swing.JLabel lblKpiTotalValue;
    private javax.swing.JLabel lblRoleScope;
    private javax.swing.JLabel lblUserBanner;
    private javax.swing.JMenuBar mnbMain;
    private javax.swing.JMenu mnuCases;
    private javax.swing.JMenu mnuOperations;
    private javax.swing.JMenu mnuParties;
    private javax.swing.JMenu mnuReports;
    private javax.swing.JMenu mnuSystem;
    private javax.swing.JPanel pnlHeader;
    private javax.swing.JPanel pnlKpiActive;
    private javax.swing.JPanel pnlKpiDebt;
    private javax.swing.JPanel pnlKpiPassive;
    private javax.swing.JPanel pnlKpiRow;
    private javax.swing.JPanel pnlKpiTotal;
    private javax.swing.JPanel pnlUpcoming;
    private javax.swing.JScrollPane scrUpcoming;
    private javax.swing.JTable tblUpcoming;
    // End of variables declaration//GEN-END:variables
}
