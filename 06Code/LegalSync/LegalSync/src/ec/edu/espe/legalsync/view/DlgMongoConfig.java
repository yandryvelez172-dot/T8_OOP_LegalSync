package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.utils.MongoConnectionManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;

/**
 * Programmatic modal Swing dialog allowing the user to configure, test, and
 * persist portable MongoDB Atlas connection credentials into
 * {@code <user.home>/.legalsync/mongo.properties}.
 *
 * @author CodeLex Team, ESPE
 */
public class DlgMongoConfig extends JDialog {

    private static final long serialVersionUID = 1L;

    private JTextField txtUri;
    private JTextField txtDatabase;
    private JLabel lblStatus;
    private JProgressBar prgTesting;
    private JButton btnTestConnection;
    private JButton btnSaveConnect;
    private JButton btnCancel;

    private SwingWorker<Boolean, Void> activeWorker;
    private boolean configurationSaved = false;

    /**
     * Creates a new modal MongoDB Atlas configuration dialog.
     *
     * @param owner parent window (may be {@code null})
     */
    public DlgMongoConfig(Window owner) {
        super(owner, "Configurar conexión a MongoDB Atlas", ModalityType.APPLICATION_MODAL);
        SwingTheme.installLookAndFeel();
        buildDialogContent();
        configureDialogBehavior();
    }

    /**
     * Displays the modal configuration dialog centered over the owner window.
     *
     * @param owner parent window (may be {@code null})
     * @return {@code true} if a verified configuration was saved; {@code false} if cancelled
     */
    public static boolean showDialog(Window owner) {
        DlgMongoConfig dialog = new DlgMongoConfig(owner);
        dialog.setVisible(true);
        return dialog.isConfigurationSaved();
    }

    /**
     * Indicates whether the user successfully verified and saved a MongoDB Atlas
     * configuration before closing the dialog.
     *
     * @return {@code true} if saved; {@code false} otherwise
     */
    public boolean isConfigurationSaved() {
        return configurationSaved;
    }

    private void buildDialogContent() {
        JPanel rootPanel = new JPanel(new BorderLayout(0, 14));
        rootPanel.setBackground(SwingTheme.BG_MAIN);
        rootPanel.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        // Header banner
        JPanel headerPanel = new JPanel(new BorderLayout(0, 4));
        headerPanel.setBackground(SwingTheme.BG_HEADER);
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, SwingTheme.GOLD_ACCENT),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)
        ));

        JLabel lblTitle = new JLabel("Configuración de MongoDB Atlas");
        lblTitle.setFont(SwingTheme.FONT_TITLE);
        lblTitle.setForeground(SwingTheme.GOLD_ACCENT);

        JLabel lblSubtitle = new JLabel(
                "<html>Ingrese la cadena de conexión de su clúster Atlas. Se guardará únicamente en su perfil local "
                + "(<b>" + MongoConnectionManager.getDefaultUserPropertiesPath() + "</b>).</html>"
        );
        lblSubtitle.setFont(SwingTheme.FONT_SMALL);
        lblSubtitle.setForeground(SwingTheme.TEXT_SECONDARY);

        headerPanel.add(lblTitle, BorderLayout.NORTH);
        headerPanel.add(lblSubtitle, BorderLayout.CENTER);
        rootPanel.add(headerPanel, BorderLayout.NORTH);

        // Form card
        JPanel formCard = new JPanel(new GridBagLayout());
        formCard.setBackground(SwingTheme.BG_CARD);
        formCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(SwingTheme.BORDER_SUBTLE, 1),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        // URI label
        JLabel lblUri = SwingTheme.createFormLabel("URI de conexión MongoDB Atlas");
        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 6, 0);
        formCard.add(lblUri, gbc);

        // URI field
        txtUri = SwingTheme.createTextField(42);
        txtUri.setFont(SwingTheme.FONT_MONO);
        txtUri.setPreferredSize(new Dimension(520, 34));
        txtUri.setToolTipText("Ejemplo: mongodb+srv://usuario:clave@cluster.mongodb.net/?retryWrites=true&w=majority");
        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 4, 0);
        formCard.add(txtUri, gbc);

        JLabel lblUriHint = new JLabel("Formato esperado: mongodb+srv://usuario:clave@cluster.mongodb.net/?retryWrites=true&w=majority");
        lblUriHint.setFont(SwingTheme.FONT_SMALL);
        lblUriHint.setForeground(SwingTheme.TEXT_SECONDARY);
        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 14, 0);
        formCard.add(lblUriHint, gbc);

        // Database label
        JLabel lblDatabase = SwingTheme.createFormLabel("Nombre de base de datos");
        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 6, 0);
        formCard.add(lblDatabase, gbc);

        // Database field
        txtDatabase = SwingTheme.createTextField(24);
        txtDatabase.setText(MongoConnectionManager.DEFAULT_DATABASE);
        txtDatabase.setPreferredSize(new Dimension(520, 34));
        txtDatabase.setToolTipText("Nombre de la base de datos en MongoDB Atlas (por defecto: legalsync_db)");
        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 14, 0);
        formCard.add(txtDatabase, gbc);

        // Progress indicator + status label
        prgTesting = new JProgressBar();
        prgTesting.setIndeterminate(true);
        prgTesting.setPreferredSize(new Dimension(520, 8));
        SwingTheme.styleProgressBar(prgTesting);
        prgTesting.setVisible(false);
        gbc.gridy = 5;
        gbc.insets = new Insets(0, 0, 6, 0);
        formCard.add(prgTesting, gbc);

        lblStatus = new JLabel(" ");
        lblStatus.setFont(SwingTheme.FONT_SMALL_BOLD);
        lblStatus.setForeground(SwingTheme.TEXT_SECONDARY);
        gbc.gridy = 6;
        gbc.insets = new Insets(0, 0, 0, 0);
        formCard.add(lblStatus, gbc);

        rootPanel.add(formCard, BorderLayout.CENTER);

        // Action buttons
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttonPanel.setOpaque(false);

        btnTestConnection = new JButton("Probar conexión");
        SwingTheme.styleSecondaryButton(btnTestConnection);
        btnTestConnection.addActionListener(e -> executeConnectionCheck(false));

        btnSaveConnect = new JButton("Guardar y conectar");
        SwingTheme.stylePrimaryButton(btnSaveConnect);
        btnSaveConnect.addActionListener(e -> executeConnectionCheck(true));

        btnCancel = new JButton("Cancelar");
        SwingTheme.styleSecondaryButton(btnCancel);
        btnCancel.addActionListener(e -> cancelAndClose());

        buttonPanel.add(btnCancel);
        buttonPanel.add(btnTestConnection);
        buttonPanel.add(btnSaveConnect);
        rootPanel.add(buttonPanel, BorderLayout.SOUTH);

        setContentPane(rootPanel);
    }

    private void configureDialogBehavior() {
        SwingTheme.applyWindowIcon(this);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setResizable(false);
        getRootPane().setDefaultButton(btnSaveConnect);

        // Allow closing the dialog via ESC key
        getRootPane().registerKeyboardAction(
                e -> cancelAndClose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW
        );

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                cancelAndClose();
            }
        });

        pack();
        setMinimumSize(new Dimension(600, getPreferredSize().height));
        setLocationRelativeTo(getOwner());
    }

    private void executeConnectionCheck(boolean saveOnSuccess) {
        if (activeWorker != null && !activeWorker.isDone()) {
            return;
        }

        String uri = txtUri.getText().trim();
        String databaseName = txtDatabase.getText().trim();
        if (databaseName.isEmpty()) {
            databaseName = MongoConnectionManager.DEFAULT_DATABASE;
            txtDatabase.setText(databaseName);
        }

        if (!MongoConnectionManager.isUsableUri(uri)) {
            String invalidMsg = "La URI de MongoDB Atlas no es válida. Debe iniciar con mongodb+srv:// o mongodb:// "
                    + "y no debe contener los marcadores <usuario>, <password> ni <cluster>.";
            setStatus("URI inválida. Revise el formato ingresado.", SwingTheme.STATE_DANGER_FG);
            SwingTheme.showValidationWarning(this, invalidMsg);
            txtUri.requestFocusInWindow();
            return;
        }

        final String targetUri = uri;
        final String targetDatabase = databaseName;

        setBusy(true);
        setStatus(
                saveOnSuccess
                        ? "Verificando conexión con MongoDB Atlas antes de guardar..."
                        : "Probando conexión con MongoDB Atlas...",
                SwingTheme.GOLD_ACCENT
        );

        activeWorker = new SwingWorker<>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return MongoConnectionManager.testConnection(targetUri, targetDatabase);
            }

            @Override
            protected void done() {
                setBusy(false);
                if (isCancelled()) {
                    setStatus("Operación cancelada.", SwingTheme.TEXT_SECONDARY);
                    return;
                }
                try {
                    Boolean ok = get();
                    if (!Boolean.TRUE.equals(ok)) {
                        handleConnectionError(new PersistenceException("ERR-MONGO-PING",
                                "El clúster de MongoDB Atlas no confirmó el ping."));
                        return;
                    }

                    if (saveOnSuccess) {
                        MongoConnectionManager.saveUserProperties(targetUri, targetDatabase);
                        configurationSaved = true;
                        setStatus("Configuración guardada correctamente.", SwingTheme.STATE_ACTIVE_FG);
                        dispose();
                    } else {
                        setStatus("Conexión verificada correctamente con MongoDB Atlas.", SwingTheme.STATE_ACTIVE_FG);
                        SwingTheme.showInfo(
                                DlgMongoConfig.this,
                                "Conexión exitosa",
                                "Se estableció conexión correctamente con MongoDB Atlas (base de datos: "
                                + targetDatabase + ")."
                        );
                    }
                } catch (CancellationException ex) {
                    setStatus("Operación cancelada.", SwingTheme.TEXT_SECONDARY);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    setStatus("La verificación fue interrumpida.", SwingTheme.STATE_DANGER_FG);
                } catch (ExecutionException ex) {
                    Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
                    handleConnectionError(cause);
                } catch (PersistenceException ex) {
                    setStatus("No se pudo guardar la configuración.", SwingTheme.STATE_DANGER_FG);
                    JOptionPane.showMessageDialog(
                            DlgMongoConfig.this,
                            "La conexión funcionó, pero no se pudo guardar el archivo de configuración.\n\n"
                            + "Detalle: " + ex.getMessage(),
                            "Error al guardar configuración",
                            JOptionPane.ERROR_MESSAGE
                    );
                }
            }
        };
        activeWorker.execute();
    }

    private void handleConnectionError(Throwable cause) {
        String diagnosis = buildUserFriendlyDiagnosis(cause);
        setStatus("No se pudo conectar con MongoDB Atlas.", SwingTheme.STATE_DANGER_FG);
        JOptionPane.showMessageDialog(
                this,
                diagnosis,
                "Error de conexión con MongoDB Atlas",
                JOptionPane.ERROR_MESSAGE
        );
    }

    private String buildUserFriendlyDiagnosis(Throwable cause) {
        String fullTraceText = collectCauseMessages(cause);
        String lower = fullTraceText.toLowerCase(Locale.ROOT);

        if (lower.contains("err-mongo-config")
                || lower.contains("connection string")
                || lower.contains("illegalargumentexception")
                || lower.contains("invalid connection string")) {
            return "La cadena de conexión (URI) tiene un formato inválido.\n"
                    + "Verifique que comience con mongodb+srv:// o mongodb:// y que los caracteres especiales "
                    + "de la contraseña estén codificados en formato URL.";
        }

        if (lower.contains("authentication failed")
                || lower.contains("bad auth")
                || lower.contains("mongosecurityexception")
                || lower.contains("command failed with error 8000")
                || lower.contains("command failed with error 18")) {
            return "Credenciales incorrectas al autenticar con MongoDB Atlas.\n"
                    + "Verifique el usuario, la contraseña y los permisos de lectura/escritura en Database Access.";
        }

        if (lower.contains("timed out")
                || lower.contains("mongotimeoutexception")
                || lower.contains("sslhandshake")
                || lower.contains("socketexception")
                || lower.contains("unknownhostexception")
                || lower.contains("mongosocketopenexception")) {
            return "No se pudo establecer comunicación con el clúster de MongoDB Atlas.\n"
                    + "Verifique su conexión a internet y asegúrese de que la dirección IP de esta computadora "
                    + "esté autorizada en Network Access de MongoDB Atlas.";
        }

        String safeMessage = (cause != null && cause.getMessage() != null && !cause.getMessage().isBlank())
                ? maskAnyEmbeddedUri(cause.getMessage().trim())
                : "No se pudo completar la conexión con MongoDB Atlas.";
        return "No se pudo conectar con MongoDB Atlas.\n\nDetalle: " + safeMessage;
    }

    private static String collectCauseMessages(Throwable throwable) {
        StringBuilder sb = new StringBuilder();
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth < 6) {
            sb.append(current.getClass().getSimpleName()).append(": ");
            if (current.getMessage() != null) {
                sb.append(current.getMessage());
            }
            sb.append('\n');
            current = current.getCause();
            depth++;
        }
        return sb.toString();
    }

    private static String maskAnyEmbeddedUri(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        int srvIdx = text.indexOf("mongodb+srv://");
        int stdIdx = text.indexOf("mongodb://");
        int start = (srvIdx >= 0) ? srvIdx : stdIdx;
        if (start < 0) {
            return text;
        }
        int end = text.indexOf(' ', start);
        if (end < 0) {
            end = text.length();
        }
        String rawUri = text.substring(start, end);
        return text.substring(0, start) + MongoConnectionManager.maskUriCredentials(rawUri) + text.substring(end);
    }

    private void setBusy(boolean busy) {
        txtUri.setEnabled(!busy);
        txtDatabase.setEnabled(!busy);
        btnTestConnection.setEnabled(!busy);
        btnSaveConnect.setEnabled(!busy);
        prgTesting.setVisible(busy);
        setCursor(busy ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }

    private void setStatus(String message, Color color) {
        lblStatus.setText(message);
        lblStatus.setForeground(color);
    }

    private void cancelAndClose() {
        if (activeWorker != null && !activeWorker.isDone()) {
            activeWorker.cancel(true);
        }
        configurationSaved = false;
        dispose();
    }
}
