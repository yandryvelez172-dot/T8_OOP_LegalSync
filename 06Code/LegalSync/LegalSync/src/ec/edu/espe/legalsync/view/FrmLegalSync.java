package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import javax.swing.JOptionPane;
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
    private final LegalSyncService service;
    private DefaultTableModel upcomingTableModel;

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

        itmUsers.setEnabled(canManageUsers);
        if (!canManageUsers) {
            itmUsers.setToolTipText("Disponible únicamente para el Director Principal.");
        } else {
            itmUsers.setToolTipText(null);
        }
        itmAuditLog.setEnabled(canViewAudit);
        if (!canViewAudit) {
            itmAuditLog.setToolTipText("Disponible únicamente para Director Principal y Socios.");
        } else {
            itmAuditLog.setToolTipText(null);
        }
        itmReports.setEnabled(canExport);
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
        openModuleFrame(new FrmUsers(this, storageSession, FrmUsers.ViewMode.USERS_ONLY));
    }//GEN-LAST:event_itmUsersActionPerformed

    private void itmChangePasswordActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmChangePasswordActionPerformed
        openModuleFrame(new FrmUsers(this, storageSession, FrmUsers.ViewMode.PASSWORD_ONLY));
    }//GEN-LAST:event_itmChangePasswordActionPerformed

    private void itmLogoutActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmLogoutActionPerformed
        performLogout();
    }//GEN-LAST:event_itmLogoutActionPerformed

    private void itmExitActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmExitActionPerformed
        confirmExitApplication();
    }//GEN-LAST:event_itmExitActionPerformed

    private void itmClientsActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmClientsActionPerformed
        openModuleFrame(new FrmClients(this, storageSession));
    }//GEN-LAST:event_itmClientsActionPerformed

    private void itmCasesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmCasesActionPerformed
        openModuleFrame(new FrmCases(this, storageSession, 0));
    }//GEN-LAST:event_itmCasesActionPerformed

    private void itmSearchCasesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmSearchCasesActionPerformed
        openModuleFrame(new FrmCases(this, storageSession, 1));
    }//GEN-LAST:event_itmSearchCasesActionPerformed

    private void itmExpensesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmExpensesActionPerformed
        openModuleFrame(new FrmExpenses(this, storageSession));
    }//GEN-LAST:event_itmExpensesActionPerformed

    private void itmScheduleActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmScheduleActionPerformed
        openModuleFrame(new FrmSchedule(this, storageSession));
    }//GEN-LAST:event_itmScheduleActionPerformed

    private void itmAttachmentsActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmAttachmentsActionPerformed
        openModuleFrame(new FrmAttachments(this, storageSession));
    }//GEN-LAST:event_itmAttachmentsActionPerformed

    private void itmReportsActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmReportsActionPerformed
        openModuleFrame(new FrmReportsAudit(this, storageSession, FrmReportsAudit.ViewMode.REPORTS_ONLY));
    }//GEN-LAST:event_itmReportsActionPerformed

    private void itmAuditLogActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmAuditLogActionPerformed
        openModuleFrame(new FrmReportsAudit(this, storageSession, FrmReportsAudit.ViewMode.AUDIT_ONLY));
    }//GEN-LAST:event_itmAuditLogActionPerformed

    private void btnRefreshActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRefreshActionPerformed
        refreshDashboard();
    }//GEN-LAST:event_btnRefreshActionPerformed

    private void btnLogoutActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLogoutActionPerformed
        performLogout();
    }//GEN-LAST:event_btnLogoutActionPerformed

    private void performLogout() {
        Object[] options = {"Cerrar sesión", "Cancelar"};
        int choice = JOptionPane.showOptionDialog(
                this,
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
            SwingTheme.showError(this, ex);
        }
        FrmLogin loginFrame = new FrmLogin(storageSession);
        loginFrame.setVisible(true);
        dispose();
    }

    private void confirmExitApplication() {
        if (SwingTheme.confirm(this, "Salir de LegalSync",
                "¿Desea cerrar la aplicación LegalSync?")) {
            try {
                service.logout();
            } catch (PersistenceException ignored) {
                // Best-effort logout audit before shutdown
            }
            storageSession.close();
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
