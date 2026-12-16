package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.User;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

/**
 * Clean two-panel NetBeans JFrame Form for institutional login, matching
 * {@code logo_tja.png} on the left brand panel ({@code #232323}) and dark
 * credential inputs on the right form panel ({@code #1C1C1E}), querying MongoDB
 * Atlas {@code users} live on sign-in and enforcing a 30-second anti-brute-force
 * lockout after 5 consecutive failures.
 *
 * @author CodeLex Team, ESPE
 */
public class FrmLogin extends javax.swing.JFrame {

    private static final long serialVersionUID = 1L;

    private final Path startupBaseDir;
    private GuiStorageSession storageSession;
    private char defaultEchoChar;
    private boolean passwordVisible = false;
    private Timer lockoutCountdownTimer;

    public FrmLogin() {
        this((Path) null);
    }

    public FrmLogin(Path baseDirectory) {
        SwingTheme.installLookAndFeel();
        this.startupBaseDir = GuiStorageSession.resolveDefaultBaseDirectory(
                baseDirectory != null ? new String[]{baseDirectory.toString()} : null);
        this.storageSession = null;
        initComponents();
        configureForm();
        initializeSessionAsync();
    }

    public FrmLogin(GuiStorageSession existingSession) {
        SwingTheme.installLookAndFeel();
        this.startupBaseDir = (existingSession != null)
                ? existingSession.getBaseDirectory()
                : GuiStorageSession.resolveDefaultBaseDirectory(null);
        this.storageSession = (existingSession != null
                && existingSession.isInitialized()
                && existingSession.isCloudConnected())
                ? existingSession
                : null;
        initComponents();
        configureForm();
        if (this.storageSession != null) {
            applySessionStateToView();
        } else {
            initializeSessionAsync();
        }
    }

    private void configureForm() {
        SwingTheme.applyExecutiveDarkTheme(this);
        SwingTheme.applyWindowIcon(this);

        Color logoBg = SwingTheme.getLogoBackgroundColor(startupBaseDir);
        pnlBrand.setBackground(logoBg);
        lblLogo.setBackground(logoBg);
        pnlBrand.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, SwingTheme.BORDER_SUBTLE));
        pnlForm.setBackground(SwingTheme.BG_MAIN);
        pnlForm.setBorder(BorderFactory.createEmptyBorder());

        defaultEchoChar = pwdPassword.getEchoChar();

        SwingTheme.stylePrimaryButton(btnLogin);
        SwingTheme.styleSecondaryButton(btnTogglePassword);
        getRootPane().setDefaultButton(btnLogin);

        lblTitle.setForeground(SwingTheme.TEXT_PRIMARY);
        lblEmail.setForeground(SwingTheme.TEXT_SECONDARY);
        lblPassword.setForeground(SwingTheme.TEXT_SECONDARY);
        lblLockoutStatus.setForeground(SwingTheme.STATE_DANGER_FG);
        lblLockoutStatus.setText(" ");

        loadBrandLogoOrFallback();
        if (storageSession != null && storageSession.isInitialized() && storageSession.isCloudConnected()) {
            SwingTheme.updateConnectionBadge(
                    lblConnectionBadge,
                    true,
                    storageSession.getConnectionBadgeText(),
                    storageSession.getStatusDetail()
            );
        } else {
            SwingTheme.updateConnectionBadge(lblConnectionBadge, false, "Conectando...", "Conectando con MongoDB Atlas...");
        }

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (SwingTheme.confirm(FrmLogin.this, "Salir del Sistema",
                        "¿Desea cerrar la aplicación LegalSync?")) {
                    stopLockoutTimer();
                    if (storageSession != null) {
                        storageSession.close();
                    }
                    dispose();
                    System.exit(0);
                }
            }
        });
    }

    private void loadBrandLogoOrFallback() {
        ImageIcon croppedLogo = SwingTheme.loadCroppedLogoIcon(startupBaseDir, 265, 290);
        if (croppedLogo != null) {
            lblLogo.setText("");
            lblLogo.setIcon(croppedLogo);
        } else {
            lblLogo.setIcon(null);
            lblLogo.setText("TORRES JIMÉNEZ & ASOCIADOS");
            lblLogo.setForeground(SwingTheme.GOLD_ACCENT);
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

        pnlBrand = new javax.swing.JPanel();
        lblLogo = new javax.swing.JLabel();
        pnlForm = new javax.swing.JPanel();
        lblConnectionBadge = new javax.swing.JLabel();
        lblTitle = new javax.swing.JLabel();
        lblEmail = new javax.swing.JLabel();
        txtEmail = new javax.swing.JTextField();
        lblPassword = new javax.swing.JLabel();
        pwdPassword = new javax.swing.JPasswordField();
        btnTogglePassword = new javax.swing.JButton();
        lblLockoutStatus = new javax.swing.JLabel();
        btnLogin = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setTitle("LegalSync — Iniciar sesión");
        setMinimumSize(new java.awt.Dimension(760, 420));
        setResizable(false);

        pnlBrand.setBackground(new java.awt.Color(35, 35, 35));

        lblLogo.setFont(new java.awt.Font("Serif", 1, 18)); // NOI18N
        lblLogo.setForeground(new java.awt.Color(214, 188, 110));
        lblLogo.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lblLogo.setText("TJA");

        javax.swing.GroupLayout pnlBrandLayout = new javax.swing.GroupLayout(pnlBrand);
        pnlBrand.setLayout(pnlBrandLayout);
        pnlBrandLayout.setHorizontalGroup(
            pnlBrandLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlBrandLayout.createSequentialGroup()
                .addGap(24, 24, 24)
                .addComponent(lblLogo, javax.swing.GroupLayout.PREFERRED_SIZE, 282, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(24, 24, 24))
        );
        pnlBrandLayout.setVerticalGroup(
            pnlBrandLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlBrandLayout.createSequentialGroup()
                .addGap(40, 40, 40)
                .addComponent(lblLogo, javax.swing.GroupLayout.DEFAULT_SIZE, 340, Short.MAX_VALUE)
                .addGap(40, 40, 40))
        );

        pnlForm.setBackground(new java.awt.Color(28, 28, 30));

        lblConnectionBadge.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        lblConnectionBadge.setForeground(new java.awt.Color(154, 154, 162));
        lblConnectionBadge.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        lblConnectionBadge.setText("● Conectando...");

        lblTitle.setFont(new java.awt.Font("SansSerif", 1, 22)); // NOI18N
        lblTitle.setForeground(new java.awt.Color(237, 237, 237));
        lblTitle.setText("Iniciar sesión");

        lblEmail.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        lblEmail.setForeground(new java.awt.Color(154, 154, 162));
        lblEmail.setText("Correo electrónico");

        lblPassword.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        lblPassword.setForeground(new java.awt.Color(154, 154, 162));
        lblPassword.setText("Contraseña");

        pwdPassword.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                pwdPasswordActionPerformed(evt);
            }
        });

        btnTogglePassword.setText("Mostrar");
        btnTogglePassword.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnTogglePasswordActionPerformed(evt);
            }
        });

        lblLockoutStatus.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        lblLockoutStatus.setForeground(new java.awt.Color(239, 107, 107));
        lblLockoutStatus.setText(" ");

        btnLogin.setText("Ingresar");
        btnLogin.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnLoginActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout pnlFormLayout = new javax.swing.GroupLayout(pnlForm);
        pnlForm.setLayout(pnlFormLayout);
        pnlFormLayout.setHorizontalGroup(
            pnlFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlFormLayout.createSequentialGroup()
                .addGap(36, 36, 36)
                .addGroup(pnlFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(pnlFormLayout.createSequentialGroup()
                        .addComponent(lblTitle)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 100, Short.MAX_VALUE)
                        .addComponent(lblConnectionBadge, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(lblEmail, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(txtEmail)
                    .addComponent(lblPassword, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(pnlFormLayout.createSequentialGroup()
                        .addComponent(pwdPassword)
                        .addGap(8, 8, 8)
                        .addComponent(btnTogglePassword, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(lblLockoutStatus, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(btnLogin, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(36, 36, 36))
        );
        pnlFormLayout.setVerticalGroup(
            pnlFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlFormLayout.createSequentialGroup()
                .addGap(26, 26, 26)
                .addGroup(pnlFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(lblTitle)
                    .addComponent(lblConnectionBadge))
                .addGap(28, 28, 28)
                .addComponent(lblEmail)
                .addGap(6, 6, 6)
                .addComponent(txtEmail, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(lblPassword)
                .addGap(6, 6, 6)
                .addGroup(pnlFormLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(pwdPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnTogglePassword, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(14, 14, 14)
                .addComponent(lblLockoutStatus, javax.swing.GroupLayout.PREFERRED_SIZE, 20, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(14, 14, 14)
                .addComponent(btnLogin, javax.swing.GroupLayout.PREFERRED_SIZE, 42, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(42, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(pnlBrand, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(pnlForm, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(pnlBrand, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(pnlForm, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void btnTogglePasswordActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnTogglePasswordActionPerformed
        passwordVisible = !passwordVisible;
        pwdPassword.setEchoChar(passwordVisible ? (char) 0 : defaultEchoChar);
        btnTogglePassword.setText(passwordVisible ? "Ocultar" : "Mostrar");
    }//GEN-LAST:event_btnTogglePasswordActionPerformed

    private void btnLoginActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLoginActionPerformed
        performLogin();
    }//GEN-LAST:event_btnLoginActionPerformed

    private void pwdPasswordActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_pwdPasswordActionPerformed
        performLogin();
    }//GEN-LAST:event_pwdPasswordActionPerformed

    private void initializeSessionAsync() {
        setControlsEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        SwingTheme.updateConnectionBadge(lblConnectionBadge, false, "Conectando...", "Conectando con MongoDB Atlas...");

        SwingWorker<GuiStorageSession, Void> worker = new SwingWorker<>() {
            @Override
            protected GuiStorageSession doInBackground() throws Exception {
                return GuiStorageSession.connectToAtlas(startupBaseDir, null);
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    GuiStorageSession session = get();
                    if (session == null || !session.isCloudConnected() || !session.isInitialized()) {
                        handleDirectAtlasFailure("No se pudo confirmar la conexión con MongoDB Atlas.");
                        return;
                    }
                    storageSession = session;
                    applySessionStateToView();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    handleDirectAtlasFailure("La conexión con MongoDB Atlas fue interrumpida.");
                } catch (ExecutionException ex) {
                    Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
                    handleDirectAtlasFailure(cause.getMessage());
                } catch (Exception ex) {
                    handleDirectAtlasFailure(ex.getMessage());
                }
            }
        };
        worker.execute();
    }

    private void handleDirectAtlasFailure(String detail) {
        storageSession = null;
        setControlsEnabled(false);
        SwingTheme.updateConnectionBadge(lblConnectionBadge, false, "Conectando...", "Esperando conexión con MongoDB Atlas...");

        String reason = (detail != null && !detail.isBlank())
                ? detail.trim()
                : "No se pudo establecer comunicación con MongoDB Atlas.";

        Object[] options = {"Configurar MongoDB...", "Reintentar", "Salir"};
        while (true) {
            int choice = JOptionPane.showOptionDialog(
                    FrmLogin.this,
                    "No se pudo conectar con MongoDB Atlas.\n"
                    + "LegalSync requiere conexión activa a la base de datos en la nube para iniciar.\n\n"
                    + "Detalle: " + reason,
                    "Error de conexión con MongoDB Atlas",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.ERROR_MESSAGE,
                    null,
                    options,
                    options[0]
            );

            if (choice == 0) {
                if (DlgMongoConfig.showDialog(FrmLogin.this)) {
                    initializeSessionAsync();
                    return;
                }
                continue;
            }
            if (choice == 1) {
                initializeSessionAsync();
                return;
            }

            stopLockoutTimer();
            dispose();
            System.exit(0);
            return;
        }
    }

    private void applySessionStateToView() {
        SwingTheme.updateConnectionBadge(
                lblConnectionBadge,
                storageSession.isCloudConnected(),
                storageSession.getConnectionBadgeText(),
                storageSession.getStatusDetail()
        );
        setControlsEnabled(true);
        syncLockoutBannerState();
        txtEmail.requestFocusInWindow();
    }

    private void setControlsEnabled(boolean enabled) {
        txtEmail.setEnabled(enabled);
        pwdPassword.setEnabled(enabled);
        btnTogglePassword.setEnabled(enabled);
        boolean locked = storageSession != null
                && storageSession.getService() != null
                && storageSession.getService().getRemainingLoginLockoutSeconds() > 0;
        btnLogin.setEnabled(enabled && !locked);
    }

    private void performLogin() {
        if (storageSession == null || storageSession.getService() == null) {
            SwingTheme.showValidationWarning(this, "El sistema aún está iniciando la sesión.");
            return;
        }

        long remaining = storageSession.getService().getRemainingLoginLockoutSeconds();
        if (remaining > 0) {
            startLockoutCountdown();
            SwingTheme.showValidationWarning(this,
                    "Acceso bloqueado temporalmente por seguridad. Espere " + remaining + " segundos.");
            return;
        }

        String email = txtEmail.getText().trim();
        String password = new String(pwdPassword.getPassword());

        if (email.isEmpty()) {
            SwingTheme.showValidationWarning(this, "Por favor, ingrese su correo electrónico institucional.");
            txtEmail.requestFocusInWindow();
            return;
        }
        if (password.isEmpty()) {
            SwingTheme.showValidationWarning(this, "Por favor, ingrese su contraseña.");
            pwdPassword.requestFocusInWindow();
            return;
        }

        try {
            User authenticatedUser = storageSession.getService().authenticate(email, password);
            stopLockoutTimer();
            FrmLegalSync mainFrame = new FrmLegalSync(storageSession, authenticatedUser);
            mainFrame.setVisible(true);
            dispose();
        } catch (LegalSyncException ex) {
            pwdPassword.setText("");
            pwdPassword.requestFocusInWindow();
            if ("ERR-LOGIN-LOCKED".equals(ex.getErrorCode())) {
                startLockoutCountdown();
            }
            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "No se pudo iniciar sesión",
                    JOptionPane.ERROR_MESSAGE
            );
        } catch (Exception ex) {
            SwingTheme.showUnexpectedError(this, ex);
        }
    }

    private void syncLockoutBannerState() {
        if (storageSession == null || storageSession.getService() == null) {
            lblLockoutStatus.setText(" ");
            return;
        }
        long remaining = storageSession.getService().getRemainingLoginLockoutSeconds();
        if (remaining > 0) {
            startLockoutCountdown();
        } else {
            lblLockoutStatus.setText(" ");
            btnLogin.setEnabled(true);
        }
    }

    private void startLockoutCountdown() {
        stopLockoutTimer();
        updateLockoutUiTick();
        lockoutCountdownTimer = new Timer(500, e -> updateLockoutUiTick());
        lockoutCountdownTimer.start();
    }

    private void updateLockoutUiTick() {
        if (storageSession == null || storageSession.getService() == null) {
            return;
        }
        long remaining = storageSession.getService().getRemainingLoginLockoutSeconds();
        if (remaining > 0) {
            btnLogin.setEnabled(false);
            lblLockoutStatus.setText("Bloqueo temporal activo: espere "
                    + remaining + " s para volver a intentar.");
        } else {
            stopLockoutTimer();
            lblLockoutStatus.setText(" ");
            btnLogin.setEnabled(true);
        }
    }

    private void stopLockoutTimer() {
        if (lockoutCountdownTimer != null && lockoutCountdownTimer.isRunning()) {
            lockoutCountdownTimer.stop();
        }
    }

    public static void main(String[] args) {
        SwingTheme.installLookAndFeel();
        Path resolvedBase = GuiStorageSession.resolveDefaultBaseDirectory(args);
        SwingUtilities.invokeLater(() -> {
            FrmLogin loginFrame = new FrmLogin(resolvedBase);
            loginFrame.setVisible(true);
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnLogin;
    private javax.swing.JButton btnTogglePassword;
    private javax.swing.JLabel lblConnectionBadge;
    private javax.swing.JLabel lblEmail;
    private javax.swing.JLabel lblLockoutStatus;
    private javax.swing.JLabel lblLogo;
    private javax.swing.JLabel lblPassword;
    private javax.swing.JLabel lblTitle;
    private javax.swing.JPanel pnlBrand;
    private javax.swing.JPanel pnlForm;
    private javax.swing.JPasswordField pwdPassword;
    private javax.swing.JTextField txtEmail;
    // End of variables declaration//GEN-END:variables
}
