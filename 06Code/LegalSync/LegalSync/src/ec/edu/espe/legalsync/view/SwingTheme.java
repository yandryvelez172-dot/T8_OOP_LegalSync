package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.net.URL;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.KeyStroke;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JPopupMenu;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.TitledBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.BasicMenuBarUI;
import javax.swing.plaf.basic.BasicProgressBarUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.plaf.basic.ComboPopup;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import javax.swing.text.JTextComponent;

/**
 * Centralized Palette A visual theme, flat cross-platform dark LookAndFeel
 * configurator (including global {@code ButtonUI} and custom vector icons for
 * {@link JOptionPane} and {@code JFileChooser}), button hierarchy helpers,
 * semantic pill table renderer, progressive bicubic logo scaler with memory
 * cache, and Spanish dialog helpers for the LegalSync desktop GUI.
 *
 * @author CodeLex Team, ESPE
 */
public final class SwingTheme {

    // Palette A (adjusted to logo_tja.png dark background)
    public static final Color BG_HEADER = new Color(0x23, 0x23, 0x23);          // #232323
    public static final Color BG_MAIN = new Color(0x1C, 0x1C, 0x1E);            // #1C1C1E
    public static final Color BG_CARD = new Color(0x26, 0x26, 0x29);            // #262629
    public static final Color BG_INPUT = new Color(0x1E, 0x1E, 0x21);           // #1E1E21
    public static final Color BG_INPUT_READONLY = new Color(0x23, 0x23, 0x26);  // #232326
    public static final Color BORDER_SUBTLE = new Color(0x38, 0x38, 0x3D);      // #38383D
    public static final Color TEXT_PRIMARY = new Color(0xED, 0xED, 0xED);       // #EDEDED
    public static final Color TEXT_SECONDARY = new Color(0x9A, 0x9A, 0xA2);     // #9A9AA2
    public static final Color GOLD_ACCENT = new Color(0xD6, 0xBC, 0x6E);        // #D6BC6E
    public static final Color BRONZE_ACCENT = new Color(0x9C, 0x6A, 0x2B);      // #9C6A2B

    // Button hierarchy & readable disabled state colors
    public static final Color BTN_PRIMARY_BG = GOLD_ACCENT;                     // #D6BC6E
    public static final Color BTN_PRIMARY_FG = BG_MAIN;                         // #1C1C1E
    public static final Color BTN_PRIMARY_BORDER = new Color(0xE2, 0xCA, 0x82); // #E2CA82
    public static final Color BTN_SECONDARY_BG = BG_CARD;                       // #262629
    public static final Color BTN_SECONDARY_HOVER = new Color(0x32, 0x32, 0x38);// #323238
    public static final Color BTN_SECONDARY_BORDER = BORDER_SUBTLE;             // #38383D
    public static final Color BTN_DANGER_BG = new Color(0xC8, 0x4B, 0x4B);      // #C84B4B
    public static final Color BTN_DANGER_BORDER = new Color(0xEF, 0x6B, 0x6B);  // #EF6B6B
    public static final Color BTN_DISABLED_BG = new Color(0x21, 0x21, 0x24);    // #212124
    public static final Color BTN_DISABLED_BORDER = new Color(0x32, 0x32, 0x37);// #323237
    public static final Color BTN_DISABLED_FG = new Color(0x6E, 0x6E, 0x76);    // #6E6E76

    // Table colors
    public static final Color TABLE_ROW_EVEN = new Color(0x20, 0x20, 0x23);     // #202023
    public static final Color TABLE_ALT_ROW = new Color(0x26, 0x26, 0x2A);      // #26262A
    public static final Color TABLE_SELECTION_BG = new Color(0x35, 0x32, 0x29); // #353229
    public static final Color TABLE_SELECTION_FG = TEXT_PRIMARY;                // #EDEDED

    // Semantic state colors (Palette A)
    public static final Color STATE_ACTIVE_FG = new Color(0x4A, 0xDE, 0x80);    // #4ADE80
    public static final Color STATE_ACTIVE_BG = new Color(0x4A, 0xDE, 0x80, 44);
    public static final Color STATE_ACTIVE_BORDER = new Color(0x4A, 0xDE, 0x80, 96);

    public static final Color STATE_PENDING_FG = new Color(0xF5, 0x9E, 0x42);   // #F59E42
    public static final Color STATE_PENDING_BG = new Color(0xF5, 0x9E, 0x42, 44);
    public static final Color STATE_PENDING_BORDER = new Color(0xF5, 0x9E, 0x42, 96);

    public static final Color STATE_DANGER_FG = new Color(0xEF, 0x6B, 0x6B);    // #EF6B6B
    public static final Color STATE_DANGER_BG = new Color(0xEF, 0x6B, 0x6B, 44);
    public static final Color STATE_DANGER_BORDER = new Color(0xEF, 0x6B, 0x6B, 96);

    public static final Color STATE_PASSIVE_FG = TEXT_SECONDARY;                // #9A9AA2
    public static final Color STATE_PASSIVE_BG = new Color(0x9A, 0x9A, 0xA2, 40);
    public static final Color STATE_PASSIVE_BORDER = new Color(0x9A, 0x9A, 0xA2, 85);

    // Compatibility aliases mapped to Palette A equivalents
    public static final Color NAVY_PRIMARY = BG_HEADER;
    public static final Color NAVY_SECONDARY = BTN_SECONDARY_BG;
    public static final Color BLUE_ACTION = BTN_PRIMARY_BG;
    public static final Color BORDER_LIGHT = BORDER_SUBTLE;
    public static final Color CLOUD_BADGE_BG = new Color(0x24, 0x38, 0x2B);
    public static final Color CLOUD_BADGE_FG = STATE_ACTIVE_FG;
    public static final Color LOCAL_BADGE_BG = new Color(0x3B, 0x30, 0x23);
    public static final Color LOCAL_BADGE_FG = STATE_PENDING_FG;
    public static final Color DANGER_BG = new Color(0x3B, 0x25, 0x27);
    public static final Color DANGER_FG = STATE_DANGER_FG;
    public static final Color INFO_BADGE_BG = BG_CARD;
    public static final Color INFO_BADGE_FG = TEXT_SECONDARY;

    // Uniform typography
    public static final Font FONT_BRAND = new Font("SansSerif", Font.BOLD, 24);
    public static final Font FONT_KPI = new Font("SansSerif", Font.BOLD, 28);
    public static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 18);
    public static final Font FONT_SUBTITLE = new Font("SansSerif", Font.BOLD, 14);
    public static final Font FONT_BODY = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("SansSerif", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("SansSerif", Font.PLAIN, 12);
    public static final Font FONT_SMALL_BOLD = new Font("SansSerif", Font.BOLD, 12);
    public static final Font FONT_MONO = new Font("Monospaced", Font.PLAIN, 12);

    private static final String LOGO_CLASSPATH = "/ec/edu/espe/legalsync/view/logo_tja.png";
    public static final float DEFAULT_WATERMARK_OPACITY = 0.07f;
    private static final String BUTTON_STATE_LISTENER_KEY = "legalsync.buttonStateListener";
    private static final String BUTTON_ROLE_KEY = "legalsync.buttonRole";
    private static final String ROLE_PRIMARY = "PRIMARY";
    private static final String ROLE_SECONDARY = "SECONDARY";
    private static final String ROLE_DANGER = "DANGER";
    private static final String FIELD_STATE_LISTENER_KEY = "legalsync.fieldStateListener";
    private static final String PILL_KIND_NONE = "NONE";
    private static final String PILL_KIND_ACTIVE = "ACTIVE";
    private static final String PILL_KIND_PENDING = "PENDING";
    private static final String PILL_KIND_DANGER = "DANGER";
    private static final String PILL_KIND_PASSIVE = "PASSIVE";

    // In-memory cached logo assets (loaded once per JVM process)
    private static boolean initialized = false;
    private static boolean logoLoadAttempted = false;
    private static BufferedImage cachedCroppedLogo = null;
    private static BufferedImage cachedTransparentLogo = null;
    private static Color cachedLogoBgColor = BG_HEADER;
    private static List<Image> cachedWindowIcons = null;
    private static final Map<String, ImageIcon> SCALED_LOGO_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, BufferedImage> SCALED_TRANSPARENT_LOGO_CACHE = new ConcurrentHashMap<>();

    private SwingTheme() {
    }

    /**
     * Installs flat cross-platform LookAndFeel overrides, registers a global
     * dark {@link GlobalFlatButtonUI} and vector dialog icons in
     * {@link UIManager} so internal {@link JOptionPane} and {@code JFileChooser}
     * controls never leak bright/beveled Metal styles, and sets Spanish labels.
     */
    public static synchronized void installLookAndFeel() {
        if (initialized) {
            return;
        }
        Locale.setDefault(Locale.of("es", "EC"));
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
            // Retain default LookAndFeel if customization is unavailable
        }

        ColorUIResource bgMainRes = new ColorUIResource(BG_MAIN);
        ColorUIResource bgCardRes = new ColorUIResource(BG_CARD);
        ColorUIResource bgHeaderRes = new ColorUIResource(BG_HEADER);
        ColorUIResource bgInputRes = new ColorUIResource(BG_INPUT);
        ColorUIResource textPrimRes = new ColorUIResource(TEXT_PRIMARY);
        ColorUIResource textSecRes = new ColorUIResource(TEXT_SECONDARY);
        ColorUIResource goldRes = new ColorUIResource(GOLD_ACCENT);
        ColorUIResource selBgRes = new ColorUIResource(TABLE_SELECTION_BG);
        ColorUIResource borderRes = new ColorUIResource(BORDER_SUBTLE);
        ColorUIResource disabledFgRes = new ColorUIResource(BTN_DISABLED_FG);

        // Strip Metal default gradient painters so every component stays flat dark
        UIManager.put("Button.gradient", null);
        UIManager.put("CheckBox.gradient", null);
        UIManager.put("MenuBar.gradient", null);
        UIManager.put("RadioButton.gradient", null);
        UIManager.put("ScrollBar.gradient", null);
        UIManager.put("ToggleButton.gradient", null);

        // Register global flat dark ButtonUI for internal JOptionPane & JFileChooser buttons
        String buttonUiClassName = GlobalFlatButtonUI.class.getName();
        UIManager.put("ButtonUI", buttonUiClassName);
        UIManager.put(buttonUiClassName, GlobalFlatButtonUI.class);

        UIManager.put("control", bgMainRes);
        UIManager.put("controlHighlight", borderRes);
        UIManager.put("controlShadow", borderRes);
        UIManager.put("controlDkShadow", bgHeaderRes);
        UIManager.put("info", bgCardRes);
        UIManager.put("infoText", textPrimRes);
        UIManager.put("text", bgInputRes);
        UIManager.put("textText", textPrimRes);
        UIManager.put("textHighlight", selBgRes);
        UIManager.put("textHighlightText", textPrimRes);
        UIManager.put("window", bgMainRes);
        UIManager.put("windowText", textPrimRes);

        UIManager.put("Panel.background", bgMainRes);
        UIManager.put("Label.foreground", textPrimRes);
        UIManager.put("OptionPane.background", bgCardRes);
        UIManager.put("OptionPane.messageForeground", textPrimRes);
        UIManager.put("OptionPane.foreground", textPrimRes);
        UIManager.put("OptionPane.border", BorderFactory.createEmptyBorder(14, 16, 12, 16));
        UIManager.put("OptionPane.buttonAreaBorder", BorderFactory.createEmptyBorder(10, 0, 2, 0));

        // Clean vector OptionPane icons matching Palette A (no retro green Metal '?')
        UIManager.put("OptionPane.questionIcon", new DialogVectorIcon(GOLD_ACCENT, "?"));
        UIManager.put("OptionPane.warningIcon", new DialogVectorIcon(STATE_PENDING_FG, "!"));
        UIManager.put("OptionPane.errorIcon", new DialogVectorIcon(STATE_DANGER_FG, "×"));
        UIManager.put("OptionPane.informationIcon", new DialogVectorIcon(STATE_ACTIVE_FG, "i"));

        UIManager.put("Button.background", bgCardRes);
        UIManager.put("Button.foreground", textPrimRes);
        UIManager.put("Button.select", new ColorUIResource(BTN_SECONDARY_HOVER));
        UIManager.put("Button.focus", borderRes);
        UIManager.put("Button.disabledText", disabledFgRes);
        UIManager.put("Button.disabledToolBarBorderBackground", new ColorUIResource(BTN_DISABLED_BORDER));
        UIManager.put("Button.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                BorderFactory.createEmptyBorder(6, 14, 6, 14)
        ));

        UIManager.put("ToggleButton.background", bgCardRes);
        UIManager.put("ToggleButton.foreground", textPrimRes);
        UIManager.put("ToggleButton.select", new ColorUIResource(BTN_SECONDARY_HOVER));
        UIManager.put("ToggleButton.disabledText", disabledFgRes);
        UIManager.put("ToggleButton.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));

        UIManager.put("TextField.background", bgInputRes);
        UIManager.put("TextField.foreground", textPrimRes);
        UIManager.put("TextField.caretForeground", goldRes);
        UIManager.put("TextField.inactiveForeground", textSecRes);
        UIManager.put("TextField.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)
        ));
        UIManager.put("PasswordField.background", bgInputRes);
        UIManager.put("PasswordField.foreground", textPrimRes);
        UIManager.put("PasswordField.caretForeground", goldRes);
        UIManager.put("TextArea.background", bgInputRes);
        UIManager.put("TextArea.foreground", textPrimRes);
        UIManager.put("TextArea.caretForeground", goldRes);

        UIManager.put("ComboBox.background", bgInputRes);
        UIManager.put("ComboBox.foreground", textPrimRes);
        UIManager.put("ComboBox.selectionBackground", selBgRes);
        UIManager.put("ComboBox.selectionForeground", textPrimRes);
        UIManager.put("ComboBox.buttonBackground", bgCardRes);
        UIManager.put("ComboBox.buttonShadow", borderRes);
        UIManager.put("ComboBox.buttonDarkShadow", borderRes);
        UIManager.put("ComboBox.buttonHighlight", borderRes);
        UIManager.put("List.background", bgInputRes);
        UIManager.put("List.foreground", textPrimRes);
        UIManager.put("List.selectionBackground", selBgRes);
        UIManager.put("List.selectionForeground", textPrimRes);
        UIManager.put("FileChooser.listViewBackground", bgInputRes);

        UIManager.put("CheckBox.background", bgCardRes);
        UIManager.put("CheckBox.foreground", textPrimRes);
        UIManager.put("CheckBox.focus", borderRes);

        UIManager.put("TabbedPane.background", bgMainRes);
        UIManager.put("TabbedPane.foreground", textSecRes);
        UIManager.put("TabbedPane.selected", bgCardRes);
        UIManager.put("TabbedPane.contentAreaColor", bgMainRes);
        UIManager.put("TabbedPane.tabAreaBackground", bgMainRes);
        UIManager.put("TabbedPane.light", borderRes);
        UIManager.put("TabbedPane.highlight", borderRes);
        UIManager.put("TabbedPane.shadow", borderRes);
        UIManager.put("TabbedPane.darkShadow", bgMainRes);
        UIManager.put("TabbedPane.focus", borderRes);

        UIManager.put("MenuBar.background", bgHeaderRes);
        UIManager.put("MenuBar.foreground", textPrimRes);
        UIManager.put("Menu.background", bgHeaderRes);
        UIManager.put("Menu.foreground", textPrimRes);
        UIManager.put("Menu.selectionBackground", new ColorUIResource(0x30, 0x30, 0x35));
        UIManager.put("Menu.selectionForeground", goldRes);
        UIManager.put("Menu.borderPainted", Boolean.FALSE);
        UIManager.put("MenuItem.background", bgCardRes);
        UIManager.put("MenuItem.foreground", textPrimRes);
        UIManager.put("MenuItem.selectionBackground", new ColorUIResource(0x30, 0x30, 0x35));
        UIManager.put("MenuItem.selectionForeground", goldRes);
        UIManager.put("MenuItem.disabledForeground", disabledFgRes);
        UIManager.put("MenuItem.borderPainted", Boolean.FALSE);
        UIManager.put("PopupMenu.background", bgCardRes);
        UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(BORDER_SUBTLE, 1));

        UIManager.put("ScrollPane.background", bgCardRes);
        UIManager.put("ScrollBar.background", bgMainRes);
        UIManager.put("ScrollBar.thumb", borderRes);
        UIManager.put("ScrollBar.thumbHighlight", borderRes);
        UIManager.put("ScrollBar.thumbDarkShadow", borderRes);
        UIManager.put("ScrollBar.thumbShadow", borderRes);
        UIManager.put("ScrollBar.track", bgMainRes);
        UIManager.put("Viewport.background", new ColorUIResource(TABLE_ROW_EVEN));

        UIManager.put("Table.background", new ColorUIResource(TABLE_ROW_EVEN));
        UIManager.put("Table.foreground", textPrimRes);
        UIManager.put("Table.alternateRowColor", new ColorUIResource(TABLE_ALT_ROW));
        UIManager.put("Table.gridColor", borderRes);
        UIManager.put("TableHeader.background", bgHeaderRes);
        UIManager.put("TableHeader.foreground", textSecRes);
        UIManager.put("TitledBorder.titleColor", textSecRes);
        UIManager.put("ToolTip.background", bgHeaderRes);
        UIManager.put("ToolTip.foreground", textPrimRes);
        UIManager.put("ToolTip.border", BorderFactory.createLineBorder(BORDER_SUBTLE, 1));

        // Spanish dialog and file-chooser labels
        UIManager.put("OptionPane.yesButtonText", "Sí");
        UIManager.put("OptionPane.noButtonText", "No");
        UIManager.put("OptionPane.cancelButtonText", "Cancelar");
        UIManager.put("OptionPane.okButtonText", "Aceptar");

        UIManager.put("FileChooser.openDialogTitleText", "Seleccionar archivo local");
        UIManager.put("FileChooser.saveDialogTitleText", "Guardar archivo");
        UIManager.put("FileChooser.lookInLabelText", "Buscar en:");
        UIManager.put("FileChooser.saveInLabelText", "Guardar en:");
        UIManager.put("FileChooser.fileNameLabelText", "Nombre del archivo:");
        UIManager.put("FileChooser.filesOfTypeLabelText", "Tipo de archivo:");
        UIManager.put("FileChooser.openButtonText", "Seleccionar");
        UIManager.put("FileChooser.openButtonToolTipText", "Elegir archivo seleccionado");
        UIManager.put("FileChooser.saveButtonText", "Guardar");
        UIManager.put("FileChooser.cancelButtonText", "Cancelar");
        UIManager.put("FileChooser.cancelButtonToolTipText", "Cancelar selección de archivo");
        UIManager.put("FileChooser.upFolderToolTipText", "Subir un nivel");
        UIManager.put("FileChooser.homeFolderToolTipText", "Carpeta principal");
        UIManager.put("FileChooser.newFolderToolTipText", "Crear carpeta nueva");
        UIManager.put("FileChooser.listViewButtonToolTipText", "Vista de lista");
        UIManager.put("FileChooser.detailsViewButtonToolTipText", "Vista de detalles");

        initialized = true;
    }

    private static synchronized void ensureLogoAssetsCached(Path fallbackBaseDir) {
        if (logoLoadAttempted && cachedCroppedLogo != null) {
            return;
        }
        logoLoadAttempted = true;
        BufferedImage rawImage = null;
        try {
            URL resourceUrl = SwingTheme.class.getResource(LOGO_CLASSPATH);
            if (resourceUrl == null) {
                resourceUrl = SwingTheme.class.getResource("logo_tja.png");
            }
            if (resourceUrl != null) {
                rawImage = ImageIO.read(resourceUrl);
            } else {
                Path candidateBase = fallbackBaseDir != null
                        ? fallbackBaseDir
                        : GuiStorageSession.resolveDefaultBaseDirectory(null);
                if (candidateBase != null) {
                    Path fallbackFile = candidateBase.resolve("src")
                            .resolve("ec").resolve("edu").resolve("espe")
                            .resolve("legalsync").resolve("view").resolve("logo_tja.png");
                    if (Files.exists(fallbackFile)) {
                        rawImage = ImageIO.read(fallbackFile.toFile());
                    }
                }
            }
        } catch (Exception ignored) {
            rawImage = null;
        }

        if (rawImage != null && rawImage.getWidth() > 0 && rawImage.getHeight() > 0) {
            int pixel00 = rawImage.getRGB(0, 0);
            cachedLogoBgColor = new Color(
                    (pixel00 >> 16) & 0xFF,
                    (pixel00 >> 8) & 0xFF,
                    pixel00 & 0xFF
            );
            cachedCroppedLogo = trimUniformBackground(rawImage);
            cachedTransparentLogo = buildTransparentLogoLayer(cachedCroppedLogo, cachedLogoBgColor);

            List<Image> icons = new ArrayList<>(4);
            for (int size : new int[]{16, 32, 48, 64}) {
                icons.add(scaleProgressiveBicubicFit(cachedCroppedLogo, size, size));
            }
            cachedWindowIcons = Collections.unmodifiableList(icons);
        }
    }

    /**
     * Returns the exact RGB background color sampled at pixel {@code (0, 0)} of
     * {@code logo_tja.png} (falling back to {@link #BG_HEADER} if unavailable),
     * cached in memory so brand panels blend seamlessly without visible borders.
     *
     * @param fallbackBaseDir optional fallback project directory
     * @return sampled background {@link Color}
     */
    public static Color getLogoBackgroundColor(Path fallbackBaseDir) {
        ensureLogoAssetsCached(fallbackBaseDir);
        return cachedLogoBgColor != null ? cachedLogoBgColor : BG_HEADER;
    }

    /**
     * Applies the cached {@code logo_tja.png} multi-resolution icon set to a
     * Swing {@link Window} without re-reading the image file from disk.
     *
     * @param window target frame or dialog
     */
    public static void applyWindowIcon(Window window) {
        if (window == null) {
            return;
        }
        ensureLogoAssetsCached(null);
        if (cachedWindowIcons != null && !cachedWindowIcons.isEmpty()) {
            window.setIconImages(cachedWindowIcons);
        }
    }

    /**
     * Transitions smoothly between workspace {@link JFrame} modules preserving
     * maximized fullscreen state or exact window bounds, showing {@code next}
     * before disposing {@code current} to eliminate visual flicker.
     *
     * @param current currently visible workspace frame
     * @param next destination workspace frame
     */
    public static void navigateTo(JFrame current, JFrame next) {
        if (next == null) {
            return;
        }
        if (current != null) {
            boolean maximized = (current.getExtendedState() & Frame.MAXIMIZED_BOTH) != 0;
            if (maximized) {
                next.setExtendedState(Frame.MAXIMIZED_BOTH);
            } else {
                next.setExtendedState(Frame.NORMAL);
                next.setBounds(current.getBounds());
            }
        }
        next.setVisible(true);
        next.toFront();
        if (current != null && current != next) {
            current.dispose();
        }
    }

    /**
     * Registers a lightweight {@link DocumentListener} on each non-null text
     * component to notify {@code markDirty} whenever the user edits form data.
     *
     * @param markDirty callback invoked on text insertion, removal, or attribute change
     * @param fields text components to monitor
     */
    public static void attachDirtyListeners(Runnable markDirty, JTextComponent... fields) {
        if (markDirty == null || fields == null) {
            return;
        }
        DocumentListener listener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                markDirty.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                markDirty.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                markDirty.run();
            }
        };
        for (JTextComponent field : fields) {
            if (field != null) {
                field.getDocument().addDocumentListener(listener);
            }
        }
    }

    /**
     * Prompts the user to confirm discarding unsaved form input before leaving
     * a module window, logging out, or exiting the application.
     *
     * @param parent parent Swing component for modal centering
     * @return {@code true} if the user confirms discarding changes; {@code false} to stay
     */
    public static boolean confirmDiscardUnsavedChanges(Component parent) {
        return confirm(
                parent,
                "Cambios sin guardar",
                "Hay datos ingresados que aún no se han guardado.\n"
                + "¿Desea salir y descartar los cambios?"
        );
    }

    /**
     * Opens a pure Java Swing Palette A interactive calendar picker dialog
     * anchored near {@code anchor} and writes the selected ISO date
     * ({@code YYYY-MM-DD}) into {@code targetField}.
     *
     * @param anchor component used to locate the owner window and popup anchor
     * @param targetField destination text field updated with {@code YYYY-MM-DD}
     */
    public static void showDatePicker(Component anchor, JTextField targetField) {
        if (targetField == null || !targetField.isEnabled()) {
            return;
        }
        LocalDate initialDate = LocalDate.now();
        String raw = targetField.getText() != null ? targetField.getText().trim() : "";
        if (!raw.isEmpty()) {
            try {
                initialDate = LocalDate.parse(raw);
            } catch (Exception ignored) {
                initialDate = LocalDate.now();
            }
        }

        Window owner = SwingUtilities.getWindowAncestor(anchor != null ? anchor : targetField);
        DarkCalendarDialog dialog = new DarkCalendarDialog(owner, initialDate, picked -> {
            targetField.setText(picked.toString());
        });

        if (anchor != null && anchor.isShowing()) {
            Point loc = anchor.getLocationOnScreen();
            Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
            int x = Math.min(loc.x, Math.max(8, screen.width - dialog.getWidth() - 12));
            int y = loc.y + anchor.getHeight() + 4;
            if (y + dialog.getHeight() > screen.height - 40) {
                y = Math.max(8, loc.y - dialog.getHeight() - 4);
            }
            dialog.setLocation(x, y);
        } else {
            dialog.setLocationRelativeTo(owner);
        }
        dialog.setVisible(true);
    }

    /**
     * Configures a date {@link JTextField} as strictly picker-driven (disabling
     * direct keyboard typing via {@code setEditable(false)} and applying a
     * hand cursor when editable by RBAC), opening {@link #showDatePicker} on
     * mouse click while respecting read-only roles.
     *
     * @param dateField target ISO date field
     * @param triggerButton optional companion calendar button
     * @param allowed {@code true} if the current role may change dates
     */
    public static void configureDatePickerField(
            JTextField dateField, JButton triggerButton, boolean allowed) {
        if (dateField == null) {
            return;
        }
        dateField.setEditable(false);
        dateField.setEnabled(allowed);
        dateField.setFocusable(false);
        dateField.setCursor(Cursor.getPredefinedCursor(
                allowed ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        if (allowed) {
            dateField.setBackground(BG_INPUT);
            dateField.setForeground(TEXT_PRIMARY);
            dateField.setToolTipText("Haga clic para seleccionar la fecha desde el calendario");
        } else {
            dateField.setToolTipText("Modo solo lectura: no puede modificar fechas");
        }
        if (triggerButton != null) {
            triggerButton.setEnabled(allowed);
            triggerButton.setToolTipText(allowed
                    ? "Abrir calendario para elegir fecha"
                    : "Modo solo lectura");
        }
        dateField.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (allowed && dateField.isEnabled()) {
                    showDatePicker(dateField, dateField);
                }
            }
        });
    }

    /**
     * Loads {@code logo_tja.png} once, trims uniform margins, scales smoothly
     * in progressive bicubic steps ({@code VALUE_INTERPOLATION_BICUBIC},
     * {@code VALUE_RENDER_QUALITY}, {@code VALUE_ANTIALIAS_ON}), and caches the
     * resulting {@link ImageIcon} in memory by dimensions.
     *
     * @param fallbackBaseDir optional project directory if resource isn't on classpath
     * @param maxWidth maximum target width in pixels
     * @param maxHeight maximum target height in pixels
     * @return cached high-sharpness {@link ImageIcon}, or {@code null} if missing
     */
    public static ImageIcon loadCroppedLogoIcon(Path fallbackBaseDir, int maxWidth, int maxHeight) {
        ensureLogoAssetsCached(fallbackBaseDir);
        if (cachedCroppedLogo == null) {
            return null;
        }
        int safeW = Math.max(1, maxWidth);
        int safeH = Math.max(1, maxHeight);
        String key = safeW + "x" + safeH;
        return SCALED_LOGO_CACHE.computeIfAbsent(key, k -> {
            BufferedImage scaled = scaleProgressiveBicubicFit(cachedCroppedLogo, safeW, safeH);
            return new ImageIcon(scaled);
        });
    }

    /**
     * Loads and returns the cached transparent-background {@code logo_tja.png}
     * scaled once via progressive bicubic downscaling to fit within
     * {@code maxWidth x maxHeight}. Preserves native alpha if the source image
     * already contains transparent pixels; otherwise applies a smooth color
     * distance ramp relative to pixel {@code (0, 0)} once and caches the result.
     *
     * @param fallbackBaseDir optional project directory if resource isn't on classpath
     * @param maxWidth maximum target width in pixels
     * @param maxHeight maximum target height in pixels
     * @return cached ARGB {@link BufferedImage}, or {@code null} if missing
     */
    public static BufferedImage loadTransparentLogoImage(Path fallbackBaseDir, int maxWidth, int maxHeight) {
        ensureLogoAssetsCached(fallbackBaseDir);
        if (cachedTransparentLogo == null) {
            return null;
        }
        int safeW = Math.max(1, maxWidth);
        int safeH = Math.max(1, maxHeight);
        String key = safeW + "x" + safeH;
        return SCALED_TRANSPARENT_LOGO_CACHE.computeIfAbsent(key,
                k -> scaleProgressiveBicubicFit(cachedTransparentLogo, safeW, safeH));
    }

    private static BufferedImage buildTransparentLogoLayer(BufferedImage src, Color bgColor) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (hasMeaningfulTransparency(src)) {
            if (src.getType() == BufferedImage.TYPE_INT_ARGB) {
                return src;
            }
            BufferedImage copy = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = copy.createGraphics();
            try {
                g2.drawImage(src, 0, 0, null);
            } finally {
                g2.dispose();
            }
            return copy;
        }

        Color refBg = (bgColor != null) ? bgColor : new Color(src.getRGB(0, 0), false);
        int bgR = refBg.getRed();
        int bgG = refBg.getGreen();
        int bgB = refBg.getBlue();

        // Smooth Hermite ramp on Euclidean RGB distance from pixel (0,0)
        // preserves fine anti-aliased golden edges and subtle shadows
        final double lowDist = 10.0;
        final double highDist = 44.0;
        final double span = highDist - lowDist;

        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = src.getRGB(x, y);
                int origAlpha = (argb >>> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;

                double dr = r - bgR;
                double dg = g - bgG;
                double db = b - bgB;
                double dist = Math.sqrt(dr * dr + dg * dg + db * db);

                double factor;
                if (dist <= lowDist) {
                    factor = 0.0;
                } else if (dist >= highDist) {
                    factor = 1.0;
                } else {
                    double t = (dist - lowDist) / span;
                    factor = t * t * (3.0 - 2.0 * t);
                }

                int outAlpha = (int) Math.round(origAlpha * factor);
                int outArgb = (outAlpha << 24) | (argb & 0x00FFFFFF);
                result.setRGB(x, y, outArgb);
            }
        }
        return result;
    }

    private static boolean hasMeaningfulTransparency(BufferedImage image) {
        if (image == null || !image.getColorModel().hasAlpha()) {
            return false;
        }
        int w = image.getWidth();
        int h = image.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int alpha = (image.getRGB(x, y) >>> 24) & 0xFF;
                if (alpha < 250) {
                    return true;
                }
            }
        }
        return false;
    }

    private static BufferedImage scaleProgressiveBicubicFit(BufferedImage src, int maxWidth, int maxHeight) {
        double ratio = Math.min(
                (double) maxWidth / src.getWidth(),
                (double) maxHeight / src.getHeight()
        );
        int targetW = Math.max(1, (int) Math.round(src.getWidth() * ratio));
        int targetH = Math.max(1, (int) Math.round(src.getHeight() * ratio));

        BufferedImage current = src;
        int curW = src.getWidth();
        int curH = src.getHeight();

        // Multi-step progressive downscaling for crisp golden lines and typography
        while (curW > targetW * 2 || curH > targetH * 2) {
            if (curW > targetW * 2) {
                curW = Math.max(targetW, curW / 2);
            }
            if (curH > targetH * 2) {
                curH = Math.max(targetH, curH / 2);
            }
            current = renderScaledStep(current, curW, curH);
        }
        if (curW != targetW || curH != targetH || current == src) {
            current = renderScaledStep(current, targetW, targetH);
        }
        return current;
    }

    private static BufferedImage renderScaledStep(BufferedImage source, int width, int height) {
        BufferedImage dest = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = dest.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.drawImage(source, 0, 0, width, height, null);
        } finally {
            g2.dispose();
        }
        return dest;
    }

    private static BufferedImage trimUniformBackground(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        int bgRgb = src.getRGB(0, 0);
        int bgR = (bgRgb >> 16) & 0xFF;
        int bgG = (bgRgb >> 8) & 0xFF;
        int bgB = bgRgb & 0xFF;

        int minX = w;
        int minY = h;
        int maxX = -1;
        int maxY = -1;

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = src.getRGB(x, y);
                int alpha = (argb >> 24) & 0xFF;
                if (alpha < 20) {
                    continue;
                }
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                int diff = Math.abs(r - bgR) + Math.abs(g - bgG) + Math.abs(b - bgB);
                if (diff > 28) {
                    if (x < minX) {
                        minX = x;
                    }
                    if (x > maxX) {
                        maxX = x;
                    }
                    if (y < minY) {
                        minY = y;
                    }
                    if (y > maxY) {
                        maxY = y;
                    }
                }
            }
        }

        if (maxX <= minX || maxY <= minY) {
            return src;
        }
        int pad = 8;
        int x0 = Math.max(0, minX - pad);
        int y0 = Math.max(0, minY - pad);
        int x1 = Math.min(w - 1, maxX + pad);
        int y1 = Math.min(h - 1, maxY + pad);
        BufferedImage sub = src.getSubimage(x0, y0, (x1 - x0) + 1, (y1 - y0) + 1);
        BufferedImage copy = new BufferedImage(sub.getWidth(), sub.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = copy.createGraphics();
        try {
            g2.drawImage(sub, 0, 0, null);
        } finally {
            g2.dispose();
        }
        return copy;
    }

    /**
     * Applies primary CTA styling: solid champagne gold ({@code #D6BC6E}) with
     * dark bold text ({@code #1C1C1E}). Automatically dims cleanly when disabled.
     *
     * @param button target button
     */
    public static void stylePrimaryButton(JButton button) {
        if (button == null) {
            return;
        }
        button.putClientProperty(BUTTON_ROLE_KEY, ROLE_PRIMARY);
        installFlatButtonUI(button);
        installButtonStateSync(button, () -> applyPrimaryButtonVisuals(button));
        applyPrimaryButtonVisuals(button);
    }

    /**
     * Applies secondary action styling: flat dark card surface ({@code #262629})
     * with subtle border ({@code #38383D}), hover ({@code #323238}), and crisp
     * white text ({@code #EDEDED}); readable muted gray when disabled.
     *
     * @param button target button
     */
    public static void styleSecondaryButton(JButton button) {
        if (button == null) {
            return;
        }
        button.putClientProperty(BUTTON_ROLE_KEY, ROLE_SECONDARY);
        installFlatButtonUI(button);
        installButtonStateSync(button, () -> applySecondaryButtonVisuals(button));
        applySecondaryButtonVisuals(button);
    }

    /**
     * Applies destructive action styling: red ({@code #EF6B6B} / {@code #C84B4B})
     * strictly when enabled, and readable muted gray ({@code #212124} /
     * {@code #323237} / {@code #6E6E76}) when disabled.
     *
     * @param button target button
     */
    public static void styleDangerButton(JButton button) {
        if (button == null) {
            return;
        }
        button.putClientProperty(BUTTON_ROLE_KEY, ROLE_DANGER);
        installFlatButtonUI(button);
        installButtonStateSync(button, () -> applyDangerButtonVisuals(button));
        applyDangerButtonVisuals(button);
    }

    private static void installFlatButtonUI(JButton button) {
        button.setUI(GlobalFlatButtonUI.INSTANCE);
        button.setBorderPainted(true);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setRolloverEnabled(true);
    }

    private static void installButtonStateSync(JButton button, Runnable stateApplier) {
        Object existing = button.getClientProperty(BUTTON_STATE_LISTENER_KEY);
        if (existing instanceof PropertyChangeListener oldListener) {
            button.removePropertyChangeListener("enabled", oldListener);
        }
        PropertyChangeListener listener = evt -> stateApplier.run();
        button.putClientProperty(BUTTON_STATE_LISTENER_KEY, listener);
        button.addPropertyChangeListener("enabled", listener);
    }

    private static void applyPrimaryButtonVisuals(JButton button) {
        button.setFont(FONT_BOLD);
        if (button.isEnabled()) {
            button.setBackground(BTN_PRIMARY_BG);
            button.setForeground(BTN_PRIMARY_FG);
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BTN_PRIMARY_BORDER, 1),
                    BorderFactory.createEmptyBorder(7, 16, 7, 16)
            ));
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        } else {
            applyDisabledButtonVisuals(button);
        }
    }

    private static void applySecondaryButtonVisuals(JButton button) {
        button.setFont(FONT_BODY);
        if (button.isEnabled()) {
            button.setBackground(BTN_SECONDARY_BG);
            button.setForeground(TEXT_PRIMARY);
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BTN_SECONDARY_BORDER, 1),
                    BorderFactory.createEmptyBorder(7, 14, 7, 14)
            ));
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        } else {
            applyDisabledButtonVisuals(button);
        }
    }

    private static void applyDangerButtonVisuals(JButton button) {
        button.setFont(FONT_BOLD);
        if (button.isEnabled()) {
            button.setBackground(BTN_DANGER_BG);
            button.setForeground(Color.WHITE);
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BTN_DANGER_BORDER, 1),
                    BorderFactory.createEmptyBorder(7, 14, 7, 14)
            ));
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        } else {
            applyDisabledButtonVisuals(button);
        }
    }

    private static void applyDisabledButtonVisuals(JButton button) {
        button.setBackground(BTN_DISABLED_BG);
        button.setForeground(BTN_DISABLED_FG);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BTN_DISABLED_BORDER, 1),
                BorderFactory.createEmptyBorder(7, 14, 7, 14)
        ));
        button.setCursor(Cursor.getDefaultCursor());
    }

    /**
     * Recursively applies Palette A across a NetBeans {@link JFrame}, sets the
     * cached institutional window icon, and keeps Matisse {@code GroupLayout}
     * geometry intact.
     *
     * @param frame target window
     */
    public static void applyExecutiveDarkTheme(JFrame frame) {
        if (frame == null) {
            return;
        }
        applyWindowIcon(frame);
        frame.getContentPane().setBackground(BG_MAIN);
        if (frame.getJMenuBar() != null) {
            styleMenuBar(frame.getJMenuBar());
        }
        applyThemeRecursive(frame.getContentPane());
        applyLogoWatermark(frame);
    }

    /**
     * Installs a subtle, non-interactive centered corporate logo watermark on
     * the target {@link JFrame} using {@link #DEFAULT_WATERMARK_OPACITY}.
     *
     * @param frame target window
     */
    public static void applyLogoWatermark(JFrame frame) {
        applyLogoWatermark(frame, DEFAULT_WATERMARK_OPACITY);
    }

    /**
     * Installs or updates a subtle, non-interactive centered corporate logo
     * watermark on the target {@link JFrame} glass pane without intercepting
     * mouse or keyboard events. Degrades gracefully if {@code logo_tja.png} is
     * unavailable at runtime.
     *
     * @param frame target window
     * @param opacity watermark opacity clamped to {@code [0.0f, 1.0f]}
     */
    public static void applyLogoWatermark(JFrame frame, float opacity) {
        if (frame == null) {
            return;
        }
        float clamped = Math.max(0.0f, Math.min(1.0f, opacity));
        if (frame.getGlassPane() instanceof LogoWatermarkPane existing) {
            existing.setWatermarkOpacity(clamped);
            existing.setVisible(true);
            return;
        }
        LogoWatermarkPane pane = new LogoWatermarkPane(frame, clamped);
        frame.setGlassPane(pane);
        pane.setVisible(true);
    }

    private static void styleMenuBar(JMenuBar menuBar) {
        menuBar.setUI(new BasicMenuBarUI() {
            @Override
            public void paint(Graphics g, JComponent c) {
                g.setColor(BG_HEADER);
                g.fillRect(0, 0, c.getWidth(), c.getHeight());
            }
        });
        menuBar.setOpaque(true);
        menuBar.setBackground(BG_HEADER);
        menuBar.setForeground(TEXT_PRIMARY);
        menuBar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_SUBTLE));

        for (int i = 0; i < menuBar.getMenuCount(); i++) {
            JMenu menu = menuBar.getMenu(i);
            if (menu != null) {
                menu.setOpaque(true);
                menu.setBackground(BG_HEADER);
                menu.setForeground(TEXT_PRIMARY);
                menu.setFont(FONT_BOLD);
                menu.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));

                JPopupMenu popup = menu.getPopupMenu();
                if (popup != null) {
                    popup.setBackground(BG_CARD);
                    popup.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE, 1));
                    for (Component popupComp : popup.getComponents()) {
                        if (popupComp instanceof JSeparator sep) {
                            sep.setForeground(BORDER_SUBTLE);
                            sep.setBackground(BG_CARD);
                        }
                    }
                }
                for (int j = 0; j < menu.getItemCount(); j++) {
                    JMenuItem item = menu.getItem(j);
                    if (item != null) {
                        item.setOpaque(true);
                        item.setBackground(BG_CARD);
                        item.setForeground(TEXT_PRIMARY);
                        item.setFont(FONT_BODY);
                        item.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
                    }
                }
            }
        }
    }

    private static void applyThemeRecursive(Component comp) {
        if (comp instanceof JPanel panel) {
            Border border = panel.getBorder();
            TitledBorder titled = extractTitledBorder(border);
            Color currentBg = panel.getBackground();
            if (titled != null) {
                panel.setOpaque(true);
                panel.setBackground(BG_CARD);
                TitledBorder darkTitle = BorderFactory.createTitledBorder(
                        BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                        titled.getTitle(),
                        TitledBorder.LEFT,
                        TitledBorder.TOP,
                        FONT_SMALL_BOLD,
                        TEXT_SECONDARY
                );
                panel.setBorder(BorderFactory.createCompoundBorder(
                        darkTitle, BorderFactory.createEmptyBorder(6, 8, 8, 8)));
            } else if (isHeaderNavyColor(currentBg)) {
                panel.setOpaque(true);
                panel.setBackground(BG_HEADER);
                panel.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, GOLD_ACCENT));
            } else if (currentBg != null && (isPureWhiteCard(currentBg) || currentBg.equals(BG_CARD))) {
                panel.setOpaque(true);
                panel.setBackground(BG_CARD);
            } else if (currentBg != null && isLightSurface(currentBg)) {
                panel.setOpaque(true);
                panel.setBackground(BG_MAIN);
            } else if (panel.isOpaque()) {
                if (!currentBg.equals(BG_HEADER) && !currentBg.equals(BG_CARD)) {
                    panel.setBackground(BG_MAIN);
                }
            }
        } else if (comp instanceof JTabbedPane tabs) {
            styleTabbedPane(tabs);
        } else if (comp instanceof JScrollPane scroll) {
            styleScrollPane(scroll);
        } else if (comp instanceof JPasswordField passField) {
            styleTextInput(passField);
        } else if (comp instanceof JTextField textField) {
            styleTextInput(textField);
        } else if (comp instanceof JTextArea textArea) {
            textArea.setBackground(BG_INPUT);
            textArea.setForeground(TEXT_PRIMARY);
            textArea.setCaretColor(GOLD_ACCENT);
            textArea.setFont(FONT_BODY);
            textArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        } else if (comp instanceof JComboBox<?> combo) {
            styleComboBox(combo);
        } else if (comp instanceof JCheckBox check) {
            styleCheckBox(check);
        } else if (comp instanceof JProgressBar progressBar) {
            styleProgressBar(progressBar);
        } else if (comp instanceof JLabel label) {
            if (!label.isOpaque()) {
                Font f = label.getFont();
                Color fg = label.getForeground();
                if (f != null && f.getSize() >= 18) {
                    label.setForeground(TEXT_PRIMARY);
                } else if (fg != null && isLegacyLightGray(fg)) {
                    label.setForeground(TEXT_SECONDARY);
                } else if (fg == null || isDarkText(fg)) {
                    label.setForeground(TEXT_PRIMARY);
                }
            }
        }

        if (comp instanceof Container container) {
            for (Component child : container.getComponents()) {
                applyThemeRecursive(child);
            }
        }
    }

    private static void styleTextInput(JTextField field) {
        Object existing = field.getClientProperty(FIELD_STATE_LISTENER_KEY);
        if (existing instanceof PropertyChangeListener oldListener) {
            field.removePropertyChangeListener("editable", oldListener);
            field.removePropertyChangeListener("enabled", oldListener);
        }
        PropertyChangeListener listener = evt -> syncTextInputColors(field);
        field.putClientProperty(FIELD_STATE_LISTENER_KEY, listener);
        field.addPropertyChangeListener("editable", listener);
        field.addPropertyChangeListener("enabled", listener);
        field.setFont(FONT_BODY);
        field.setCaretColor(GOLD_ACCENT);
        field.setSelectionColor(TABLE_SELECTION_BG);
        field.setSelectedTextColor(TEXT_PRIMARY);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)
        ));
        syncTextInputColors(field);
    }

    private static void syncTextInputColors(JTextField field) {
        boolean active = field.isEditable() && field.isEnabled();
        field.setOpaque(true);
        field.setBackground(active ? BG_INPUT : BG_INPUT_READONLY);
        field.setForeground(active ? TEXT_PRIMARY : TEXT_SECONDARY);
        field.setDisabledTextColor(TEXT_SECONDARY);
    }

    private static void styleComboBox(JComboBox<?> combo) {
        combo.setFont(FONT_BODY);
        combo.setBackground(BG_INPUT);
        combo.setForeground(TEXT_PRIMARY);
        combo.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE, 1));
        combo.setUI(new FlatDarkComboBoxUI());
        combo.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                setFont(FONT_BODY);
                setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                if (isSelected) {
                    setBackground(TABLE_SELECTION_BG);
                    setForeground(TEXT_PRIMARY);
                } else {
                    setBackground(BG_INPUT);
                    setForeground(TEXT_PRIMARY);
                }
                return this;
            }
        });
        if (combo.isEditable() && combo.getEditor() != null) {
            Component editorComp = combo.getEditor().getEditorComponent();
            if (editorComp instanceof JTextField editorField) {
                editorField.setOpaque(true);
                editorField.setBackground(BG_INPUT);
                editorField.setForeground(TEXT_PRIMARY);
                editorField.setDisabledTextColor(TEXT_SECONDARY);
                editorField.setCaretColor(GOLD_ACCENT);
                editorField.setFont(FONT_BODY);
                editorField.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 6));
            }
        }
    }

    private static void styleCheckBox(JCheckBox check) {
        check.setOpaque(false);
        check.setFocusPainted(false);
        check.setForeground(TEXT_PRIMARY);
        check.setFont(FONT_BODY);
        check.setIcon(new FlatCheckBoxIcon(false));
        check.setSelectedIcon(new FlatCheckBoxIcon(true));
        check.setDisabledIcon(new FlatCheckBoxIcon(false));
        check.setDisabledSelectedIcon(new FlatCheckBoxIcon(true));
    }

    private static void styleTabbedPane(JTabbedPane tabs) {
        tabs.setOpaque(true);
        tabs.setBackground(BG_MAIN);
        tabs.setForeground(TEXT_PRIMARY);
        tabs.setFont(FONT_BOLD);
        tabs.setUI(new FlatDarkTabbedPaneUI());
    }

    private static void styleScrollPane(JScrollPane scroll) {
        scroll.setBackground(BG_CARD);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE, 1));
        if (scroll.getViewport() != null) {
            scroll.getViewport().setBackground(TABLE_ROW_EVEN);
        }
        JPanel corner = new JPanel();
        corner.setBackground(BG_HEADER);
        scroll.setCorner(JScrollPane.UPPER_RIGHT_CORNER, corner);
        if (scroll.getVerticalScrollBar() != null) {
            scroll.getVerticalScrollBar().setUI(new FlatDarkScrollBarUI());
        }
        if (scroll.getHorizontalScrollBar() != null) {
            scroll.getHorizontalScrollBar().setUI(new FlatDarkScrollBarUI());
        }
    }

    public static void styleProgressBar(JProgressBar progressBar) {
        if (progressBar == null) {
            return;
        }
        progressBar.setBackground(BG_MAIN);
        progressBar.setForeground(GOLD_ACCENT);
        progressBar.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE, 1));
        progressBar.setUI(new BasicProgressBarUI() {
            @Override
            protected Color getSelectionBackground() {
                return TEXT_PRIMARY;
            }

            @Override
            protected Color getSelectionForeground() {
                return BG_MAIN;
            }
        });
    }

    /**
     * Styles a clean KPI card panel with Palette A surface and subtle border.
     *
     * @param card card container panel
     * @param valueLabel large numeric/metric value label
     * @param captionLabel secondary caption label
     */
    public static void styleKpiCard(JPanel card, JLabel valueLabel, JLabel captionLabel) {
        if (card != null) {
            card.setOpaque(true);
            card.setBackground(BG_CARD);
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                    BorderFactory.createEmptyBorder(14, 16, 14, 16)
            ));
        }
        if (valueLabel != null) {
            valueLabel.setFont(FONT_KPI);
            valueLabel.setForeground(TEXT_PRIMARY);
        }
        if (captionLabel != null) {
            captionLabel.setFont(FONT_SMALL);
            captionLabel.setForeground(TEXT_SECONDARY);
        }
    }

    private static TitledBorder extractTitledBorder(Border border) {
        if (border instanceof TitledBorder tb) {
            return tb;
        }
        if (border instanceof CompoundBorder cb) {
            TitledBorder outer = extractTitledBorder(cb.getOutsideBorder());
            return (outer != null) ? outer : extractTitledBorder(cb.getInsideBorder());
        }
        return null;
    }

    private static boolean isHeaderNavyColor(Color c) {
        return c != null && ((c.getRed() == 20 && c.getGreen() == 36 && c.getBlue() == 62)
                || (c.getRed() == 17 && c.getGreen() == 19 && c.getBlue() == 24)
                || c.equals(BG_HEADER));
    }

    private static boolean isPureWhiteCard(Color c) {
        return c != null && c.getRed() == 255 && c.getGreen() == 255 && c.getBlue() == 255;
    }

    private static boolean isLightSurface(Color c) {
        return c != null && (c.getRed() + c.getGreen() + c.getBlue()) > 520;
    }

    private static boolean isLegacyLightGray(Color c) {
        return c != null && c.getRed() >= 150 && c.getGreen() >= 150 && c.getBlue() >= 150
                && !c.equals(TEXT_PRIMARY);
    }

    private static boolean isDarkText(Color c) {
        return c != null && (c.getRed() + c.getGreen() + c.getBlue()) < 220;
    }

    /**
     * Generic strongly typed wrapper for JComboBox items displaying Spanish text.
     *
     * @param <T> underlying domain type
     */
    public static final class ComboItem<T> {

        private final T value;
        private final String label;

        public ComboItem(T value, String label) {
            this.value = value;
            this.label = (label != null) ? label : "";
        }

        public T getValue() {
            return value;
        }

        public String getLabel() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public static <T> T getSelectedComboValue(JComboBox<ComboItem<T>> comboBox) {
        if (comboBox == null) {
            return null;
        }
        int idx = comboBox.getSelectedIndex();
        if (idx < 0 || idx >= comboBox.getItemCount()) {
            return null;
        }
        ComboItem<T> item = comboBox.getItemAt(idx);
        return (item != null) ? item.getValue() : null;
    }

    public interface RefreshableView {

        void refreshData();
    }

    /**
     * Creates a DefaultTableModel where direct cell editing is strictly disabled.
     *
     * @param columnNames Spanish column headers
     * @return non-editable table model
     */
    public static DefaultTableModel createNonEditableTableModel(String... columnNames) {
        return new DefaultTableModel(columnNames, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    /**
     * Applies Palette A styling, neutral dark table headers ({@code #232323}
     * with {@code #9A9AA2} bold labels), alternating row stripes, and rounded
     * semantic status pills ({@code #4ADE80}, {@code #F59E42}, {@code #EF6B6B}).
     *
     * @param table target JTable
     */
    public static void styleTable(JTable table) {
        table.setDefaultEditor(Object.class, null);
        table.setFont(FONT_BODY);
        table.setRowHeight(32);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setBackground(TABLE_ROW_EVEN);
        table.setForeground(TEXT_PRIMARY);
        table.setGridColor(BORDER_SUBTLE);
        table.setSelectionBackground(TABLE_SELECTION_BG);
        table.setSelectionForeground(TABLE_SELECTION_FG);
        table.getTableHeader().setReorderingAllowed(false);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_SMALL_BOLD);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 34));
        header.setBackground(BG_HEADER);
        header.setForeground(TEXT_SECONDARY);
        header.setOpaque(true);

        DefaultTableCellRenderer headerRenderer = new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                setBackground(BG_HEADER);
                setForeground(TEXT_SECONDARY);
                setFont(FONT_SMALL_BOLD);
                setHorizontalAlignment(SwingConstants.LEFT);
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 1, BORDER_SUBTLE),
                        BorderFactory.createEmptyBorder(0, 10, 0, 10)
                ));
                return this;
            }
        };
        header.setDefaultRenderer(headerRenderer);
        table.setDefaultRenderer(Object.class, new SemanticPillCellRenderer());
    }

    /**
     * Configures preferred column widths on a {@link JTable} and optionally
     * compacts trailing technical ID columns so meaningful text is never truncated.
     *
     * @param table target JTable
     * @param preferredWidths array of preferred pixel widths
     * @param trailingIdColumnsCount number of trailing columns to keep compact
     */
    public static void configureColumnWidths(JTable table, int[] preferredWidths, int trailingIdColumnsCount) {
        if (table == null || preferredWidths == null) {
            return;
        }
        TableColumnModel colModel = table.getColumnModel();
        int count = Math.min(colModel.getColumnCount(), preferredWidths.length);
        int compactStart = Math.max(0, colModel.getColumnCount() - Math.max(0, trailingIdColumnsCount));
        for (int i = 0; i < count; i++) {
            TableColumn col = colModel.getColumn(i);
            int width = preferredWidths[i];
            col.setPreferredWidth(width);
            if (i >= compactStart) {
                col.setMinWidth(45);
                col.setMaxWidth(Math.max(85, width + 15));
            } else {
                col.setMinWidth(Math.min(70, width));
                col.setMaxWidth(Integer.MAX_VALUE);
            }
        }
    }

    /**
     * Hides a technical column visually ({@code minWidth = maxWidth =
     * preferredWidth = 0}, {@code resizable = false}) while keeping it intact
     * in both {@code TableModel} and {@code TableColumnModel} so row sorting
     * and {@code convertRowIndexToModel} lookups never throw index errors.
     * Call after {@link #configureColumnWidths}.
     *
     * @param table target JTable
     * @param columnIndex view column index to hide
     */
    public static void hideColumnInView(JTable table, int columnIndex) {
        if (table == null) {
            return;
        }
        TableColumnModel colModel = table.getColumnModel();
        if (columnIndex < 0 || columnIndex >= colModel.getColumnCount()) {
            return;
        }
        TableColumn col = colModel.getColumn(columnIndex);
        col.setMinWidth(0);
        col.setMaxWidth(0);
        col.setPreferredWidth(0);
        col.setWidth(0);
        col.setResizable(false);
    }

    public static JScrollPane wrapTable(JTable table) {
        styleTable(table);
        JScrollPane scrollPane = new JScrollPane(table);
        styleScrollPane(scrollPane);
        return scrollPane;
    }

    public static JPanel createCardPanel(String title) {
        JPanel card = new JPanel(new BorderLayout(8, 8));
        card.setBackground(BG_CARD);
        Border line = BorderFactory.createLineBorder(BORDER_SUBTLE, 1);
        if (title != null && !title.trim().isEmpty()) {
            Border titled = BorderFactory.createTitledBorder(
                    line, " " + title.trim() + " ",
                    TitledBorder.LEFT,
                    TitledBorder.TOP,
                    FONT_SUBTITLE, TEXT_SECONDARY);
            card.setBorder(BorderFactory.createCompoundBorder(
                    titled, BorderFactory.createEmptyBorder(8, 10, 10, 10)));
        } else {
            card.setBorder(BorderFactory.createCompoundBorder(
                    line, BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        }
        return card;
    }

    public static JButton createPrimaryButton(String text) {
        JButton button = new JButton(text);
        stylePrimaryButton(button);
        return button;
    }

    public static JButton createAccentButton(String text) {
        JButton button = new JButton(text);
        stylePrimaryButton(button);
        return button;
    }

    public static JButton createSecondaryButton(String text) {
        JButton button = new JButton(text);
        styleSecondaryButton(button);
        return button;
    }

    public static JButton createDangerButton(String text) {
        JButton button = new JButton(text);
        styleDangerButton(button);
        return button;
    }

    public static JTextField createTextField(int columns) {
        JTextField field = new JTextField(columns);
        styleTextInput(field);
        return field;
    }

    public static JLabel createFormLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(FONT_BOLD);
        label.setForeground(TEXT_PRIMARY);
        return label;
    }

    public static JLabel createConnectionBadge(boolean cloudConnected, String badgeText, String tooltip) {
        JLabel badge = new JLabel("", SwingConstants.RIGHT);
        updateConnectionBadge(badge, cloudConnected, badgeText, tooltip);
        return badge;
    }

    /**
     * Renders a discreet status dot ({@code ● Conectado} or {@code ● Modo local})
     * without heavy bordered boxes or database driver jargon. Technical details
     * remain accessible via tooltip on hover.
     *
     * @param badge target JLabel
     * @param cloudConnected true when Atlas connection is active
     * @param badgeText status hint or "Conectando..."
     * @param tooltip detailed hover tooltip
     */
    public static void updateConnectionBadge(JLabel badge, boolean cloudConnected, String badgeText, String tooltip) {
        if (badge == null) {
            return;
        }
        badge.setOpaque(false);
        badge.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        badge.setFont(FONT_SMALL_BOLD);
        boolean connecting = badgeText != null && badgeText.toLowerCase(Locale.ROOT).contains("conectando");
        if (connecting) {
            badge.setText("● Conectando...");
            badge.setForeground(TEXT_SECONDARY);
        } else if (cloudConnected) {
            badge.setText("● Conectado");
            badge.setForeground(STATE_ACTIVE_FG);
        } else {
            badge.setText("● Modo local");
            badge.setForeground(STATE_PENDING_FG);
        }
        if (tooltip != null && !tooltip.isEmpty()) {
            badge.setToolTipText(tooltip);
        }
    }

    public static void addFormRow(JPanel formPanel, int row, String labelText, JComponent inputComponent) {
        GridBagConstraints gbcLabel = new GridBagConstraints();
        gbcLabel.gridx = 0;
        gbcLabel.gridy = row;
        gbcLabel.anchor = GridBagConstraints.WEST;
        gbcLabel.insets = new Insets(6, 6, 6, 12);
        formPanel.add(createFormLabel(labelText), gbcLabel);

        GridBagConstraints gbcField = new GridBagConstraints();
        gbcField.gridx = 1;
        gbcField.gridy = row;
        gbcField.weightx = 1.0;
        gbcField.fill = GridBagConstraints.HORIZONTAL;
        gbcField.insets = new Insets(6, 0, 6, 6);
        formPanel.add(inputComponent, gbcField);
    }

    public static String formatCurrency(double amount) {
        return String.format(Locale.US, "$%.2f", amount);
    }

    public static void showError(Component parent, LegalSyncException ex) {
        JOptionPane.showMessageDialog(
                parent,
                ex.getMessage(),
                "No se pudo completar la operación",
                JOptionPane.WARNING_MESSAGE
        );
    }

    public static void showValidationWarning(Component parent, String message) {
        JOptionPane.showMessageDialog(
                parent,
                message,
                "Validación de datos",
                JOptionPane.WARNING_MESSAGE
        );
    }

    public static void showUnexpectedError(Component parent, Exception ex) {
        JOptionPane.showMessageDialog(
                parent,
                "Ocurrió un error inesperado: " + ex.getMessage(),
                "Error del sistema",
                JOptionPane.ERROR_MESSAGE
        );
    }

    /**
     * Walks the {@link Throwable#getCause()} chain in an OS-language-independent
     * manner to detect file-write I/O failures ({@link FileSystemException},
     * {@link AccessDeniedException}, or {@link IOException}).
     *
     * @param error throwable thrown during file export
     * @return {@code true} if an I/O or file-access exception is in the cause chain
     */
    public static boolean isFileWriteIoException(Throwable error) {
        Throwable cursor = error;
        while (cursor != null) {
            if (cursor instanceof FileSystemException
                    || cursor instanceof AccessDeniedException
                    || cursor instanceof IOException) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    /**
     * Displays a user-friendly, multi-line dialog when saving a CSV or PDF
     * fails due to a file-in-use or write-permission I/O error, while
     * preserving standard domain/system error dialogs for all other failures.
     *
     * @param parent parent Swing component
     * @param error exception caught during export
     */
    public static void showFileExportError(Component parent, Throwable error) {
        if (isFileWriteIoException(error)) {
            JOptionPane.showMessageDialog(
                    parent,
                    "No se pudo guardar el archivo.\n"
                    + "Verifique que no esté abierto en otro programa (como Excel o el navegador)\n"
                    + "y que tenga permisos de escritura, o elija otro nombre e intente nuevamente.",
                    "No se pudo guardar el archivo",
                    JOptionPane.ERROR_MESSAGE
            );
        } else if (error instanceof LegalSyncException lse) {
            showError(parent, lse);
        } else if (error instanceof Exception ex) {
            showUnexpectedError(parent, ex);
        } else {
            JOptionPane.showMessageDialog(
                    parent,
                    "Ocurrió un error inesperado al exportar el archivo.",
                    "Error del sistema",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public static void showInfo(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(
                parent,
                message,
                title,
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    public static boolean confirm(Component parent, String title, String question) {
        int result = JOptionPane.showConfirmDialog(
                parent,
                question,
                title,
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        return result == JOptionPane.YES_OPTION;
    }

    private static String classifySemanticPill(String text) {
        if (text == null || text.isEmpty()) {
            return PILL_KIND_NONE;
        }
        String upper = text.trim().toUpperCase(Locale.ROOT);
        if (upper.equals("PAGADO EN SU TOTALIDAD") || upper.equals("PAGADO")
                || upper.startsWith("PAGADO (") || upper.equals("COMPLETADA")
                || upper.equals("ACTIVO") || upper.equals("AL DÍA")) {
            return PILL_KIND_ACTIVE;
        }
        if (upper.equals("PENDIENTE") || upper.startsWith("PENDIENTE (")
                || upper.equals("HOY") || upper.equals("SUSPENDIDO")
                || upper.equals("CON SALDOS PENDIENTES")) {
            return PILL_KIND_PENDING;
        }
        if (upper.equals("VENCIDA") || upper.startsWith("VENCIDA") || upper.equals("INACTIVO")) {
            return PILL_KIND_DANGER;
        }
        if (upper.equals("PASIVO")) {
            return PILL_KIND_PASSIVE;
        }
        return PILL_KIND_NONE;
    }

    private static final class SemanticPillCellRenderer extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;
        private String activePillKind = PILL_KIND_NONE;
        private String rawText = "";
        private Color cellRowBg = TABLE_ROW_EVEN;

        @Override
        public Component getTableCellRendererComponent(JTable tbl, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
            this.rawText = (value != null) ? value.toString().trim() : "";
            this.activePillKind = classifySemanticPill(this.rawText);
            this.cellRowBg = isSelected
                    ? TABLE_SELECTION_BG
                    : ((row % 2 == 0) ? TABLE_ROW_EVEN : TABLE_ALT_ROW);

            setBackground(this.cellRowBg);
            setOpaque(true);

            if (!PILL_KIND_NONE.equals(activePillKind)) {
                setFont(FONT_SMALL_BOLD);
                setText("");
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            } else {
                setFont(FONT_BODY);
                setForeground(TEXT_PRIMARY);
                setText(rawText);
                setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (PILL_KIND_NONE.equals(activePillKind) || rawText.isEmpty()) {
                return;
            }

            Color fg;
            Color bg;
            Color border;
            switch (activePillKind) {
                case PILL_KIND_ACTIVE -> {
                    fg = STATE_ACTIVE_FG;
                    bg = STATE_ACTIVE_BG;
                    border = STATE_ACTIVE_BORDER;
                }
                case PILL_KIND_PENDING -> {
                    fg = STATE_PENDING_FG;
                    bg = STATE_PENDING_BG;
                    border = STATE_PENDING_BORDER;
                }
                case PILL_KIND_DANGER -> {
                    fg = STATE_DANGER_FG;
                    bg = STATE_DANGER_BG;
                    border = STATE_DANGER_BORDER;
                }
                default -> {
                    fg = STATE_PASSIVE_FG;
                    bg = STATE_PASSIVE_BG;
                    border = STATE_PASSIVE_BORDER;
                }
            }

            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(FONT_SMALL_BOLD);
                FontMetrics fm = g2.getFontMetrics();
                int textW = fm.stringWidth(rawText);
                int maxPillW = Math.max(24, getWidth() - 12);
                int pillW = Math.min(maxPillW, textW + 18);
                int pillH = 22;
                int x = 6;
                int y = Math.max(2, (getHeight() - pillH) / 2);

                RoundRectangle2D pill = new RoundRectangle2D.Float(x, y, pillW, pillH, 11f, 11f);
                g2.setColor(bg);
                g2.fill(pill);
                g2.setColor(border);
                g2.draw(pill);

                String drawText = rawText;
                if (textW > maxPillW - 14) {
                    int limit = maxPillW - 18;
                    while (drawText.length() > 3 && fm.stringWidth(drawText + "...") > limit) {
                        drawText = drawText.substring(0, drawText.length() - 1);
                    }
                    drawText = drawText + "...";
                }
                int textX = x + Math.max(8, (pillW - fm.stringWidth(drawText)) / 2);
                int textY = y + ((pillH - fm.getHeight()) / 2) + fm.getAscent();
                g2.setColor(fg);
                g2.drawString(drawText, textX, textY);
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * Global flat dark {@link BasicButtonUI} registered in {@code UIDefaults}
     * so both application buttons and internal Swing buttons ({@link JOptionPane}
     * and {@code JFileChooser}) render cleanly on dark surfaces.
     */
    public static final class GlobalFlatButtonUI extends BasicButtonUI {

        static final GlobalFlatButtonUI INSTANCE = new GlobalFlatButtonUI();

        public static ComponentUI createUI(JComponent c) {
            return INSTANCE;
        }

        @Override
        protected void installDefaults(AbstractButton b) {
            super.installDefaults(b);
            b.setOpaque(true);
            b.setContentAreaFilled(true);
            b.setFocusPainted(false);
            b.setBorderPainted(true);
            b.setRolloverEnabled(true);
            if (b.getClientProperty(BUTTON_ROLE_KEY) == null) {
                b.setBackground(BTN_SECONDARY_BG);
                b.setForeground(TEXT_PRIMARY);
                b.setFont(FONT_BODY);
                String label = b.getText();
                if (label == null || label.isEmpty()) {
                    b.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                            BorderFactory.createEmptyBorder(4, 6, 4, 6)
                    ));
                } else {
                    b.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                            BorderFactory.createEmptyBorder(6, 14, 6, 14)
                    ));
                }
            }
        }

        @Override
        public void paint(Graphics g, JComponent c) {
            AbstractButton b = (AbstractButton) c;
            Object role = b.getClientProperty(BUTTON_ROLE_KEY);
            Color fill;
            if (!b.isEnabled()) {
                fill = BTN_DISABLED_BG;
            } else if (role == null || ROLE_SECONDARY.equals(role)) {
                if (b.getModel().isPressed()) {
                    fill = BG_MAIN;
                } else if (b.getModel().isRollover()) {
                    fill = BTN_SECONDARY_HOVER;
                } else {
                    fill = BTN_SECONDARY_BG;
                }
            } else {
                Color base = b.getBackground();
                if (b.getModel().isPressed()) {
                    fill = base.darker();
                } else if (b.getModel().isRollover()) {
                    fill = brightenColor(base, 14);
                } else {
                    fill = base;
                }
            }
            g.setColor(fill);
            g.fillRect(0, 0, c.getWidth(), c.getHeight());
            super.paint(g, c);
        }

        @Override
        protected void paintText(Graphics g, AbstractButton b, Rectangle textRect, String text) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(b.getFont());
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(b.isEnabled() ? b.getForeground() : BTN_DISABLED_FG);
                g2.drawString(text, textRect.x, textRect.y + fm.getAscent());
            } finally {
                g2.dispose();
            }
        }

        private static Color brightenColor(Color base, int delta) {
            int r = Math.min(255, base.getRed() + delta);
            int g = Math.min(255, base.getGreen() + delta);
            int b = Math.min(255, base.getBlue() + delta);
            return new Color(r, g, b);
        }
    }

    private static final class DialogVectorIcon implements Icon {

        private static final int ICON_SIZE = 34;
        private static final Font SYMBOL_FONT = new Font("SansSerif", Font.BOLD, 18);

        private final Color accent;
        private final Color softFill;
        private final String symbol;

        DialogVectorIcon(Color accent, String symbol) {
            this.accent = accent;
            this.softFill = new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 38);
            this.symbol = symbol;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                Ellipse2D circle = new Ellipse2D.Float(x + 2f, y + 2f, ICON_SIZE - 4f, ICON_SIZE - 4f);
                g2.setColor(softFill);
                g2.fill(circle);
                g2.setStroke(new BasicStroke(1.8f));
                g2.setColor(accent);
                g2.draw(circle);

                g2.setFont(SYMBOL_FONT);
                FontMetrics fm = g2.getFontMetrics();
                int tx = x + (ICON_SIZE - fm.stringWidth(symbol)) / 2;
                int ty = y + ((ICON_SIZE - fm.getHeight()) / 2) + fm.getAscent();
                g2.drawString(symbol, tx, ty);
            } finally {
                g2.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return ICON_SIZE;
        }

        @Override
        public int getIconHeight() {
            return ICON_SIZE;
        }
    }

    private static final class FlatDarkComboBoxUI extends BasicComboBoxUI {

        @Override
        protected JButton createArrowButton() {
            JButton arrow = new JButton() {
                private static final long serialVersionUID = 1L;

                @Override
                public void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    try {
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(BG_CARD);
                        g2.fillRect(0, 0, getWidth(), getHeight());
                        g2.setColor(BORDER_SUBTLE);
                        g2.drawLine(0, 0, 0, getHeight());
                        int cx = getWidth() / 2;
                        int cy = getHeight() / 2;
                        Polygon tri = new Polygon(
                                new int[]{cx - 4, cx + 4, cx},
                                new int[]{cy - 2, cy - 2, cy + 3},
                                3
                        );
                        g2.setColor(comboBox.isEnabled() ? TEXT_SECONDARY : BTN_DISABLED_FG);
                        g2.fill(tri);
                    } finally {
                        g2.dispose();
                    }
                }
            };
            arrow.setBorder(BorderFactory.createEmptyBorder());
            arrow.setFocusPainted(false);
            arrow.setOpaque(true);
            arrow.setBackground(BG_CARD);
            return arrow;
        }

        @Override
        protected ComboPopup createPopup() {
            BasicComboPopup popup = new BasicComboPopup(comboBox) {
                private static final long serialVersionUID = 1L;

                @Override
                protected JScrollPane createScroller() {
                    JScrollPane sp = super.createScroller();
                    sp.setBorder(BorderFactory.createEmptyBorder());
                    sp.getViewport().setBackground(BG_INPUT);
                    if (sp.getVerticalScrollBar() != null) {
                        sp.getVerticalScrollBar().setUI(new FlatDarkScrollBarUI());
                    }
                    return sp;
                }
            };
            popup.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE, 1));
            return popup;
        }

        @Override
        public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
            g.setColor(comboBox.isEnabled() ? BG_INPUT : BG_INPUT_READONLY);
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }
    }

    private static final class FlatDarkTabbedPaneUI extends BasicTabbedPaneUI {

        @Override
        protected void installDefaults() {
            super.installDefaults();
            tabAreaInsets = new Insets(6, 6, 0, 6);
            contentBorderInsets = new Insets(2, 2, 2, 2);
            tabInsets = new Insets(8, 16, 8, 16);
            selectedTabPadInsets = new Insets(0, 0, 0, 0);
        }

        @Override
        protected void paintTabArea(Graphics g, int tabPlacement, int selectedIndex) {
            g.setColor(BG_MAIN);
            g.fillRect(0, 0, tabPane.getWidth(), tabPane.getHeight());
            super.paintTabArea(g, tabPlacement, selectedIndex);
        }

        @Override
        protected void paintTabBackground(Graphics g, int tabPlacement, int tabIndex,
                int x, int y, int w, int h, boolean isSelected) {
            g.setColor(isSelected ? BG_CARD : BG_MAIN);
            g.fillRect(x, y, w, h);
        }

        @Override
        protected void paintTabBorder(Graphics g, int tabPlacement, int tabIndex,
                int x, int y, int w, int h, boolean isSelected) {
            g.setColor(BORDER_SUBTLE);
            g.drawRect(x, y, w - 1, h - 1);
            if (isSelected) {
                g.setColor(GOLD_ACCENT);
                g.fillRect(x + 1, y + h - 3, w - 2, 3);
            }
        }

        @Override
        protected void paintFocusIndicator(Graphics g, int tabPlacement, Rectangle[] rects,
                int tabIndex, Rectangle iconRect, Rectangle textRect, boolean isSelected) {
            // Omit dotted focus ring for clean flat tabs
        }

        @Override
        protected void paintContentBorder(Graphics g, int tabPlacement, int selectedIndex) {
            int top = calculateTabAreaHeight(tabPlacement, runCount, maxTabHeight);
            g.setColor(BORDER_SUBTLE);
            g.drawRect(0, top, tabPane.getWidth() - 1, tabPane.getHeight() - top - 1);
        }

        @Override
        protected void paintText(Graphics g, int tabPlacement, Font font, FontMetrics metrics,
                int tabIndex, String title, Rectangle textRect, boolean isSelected) {
            g.setFont(isSelected ? FONT_BOLD : FONT_BODY);
            if (!tabPane.isEnabledAt(tabIndex)) {
                g.setColor(BTN_DISABLED_FG);
            } else {
                g.setColor(isSelected ? TEXT_PRIMARY : TEXT_SECONDARY);
            }
            g.drawString(title, textRect.x, textRect.y + metrics.getAscent());
        }
    }

    private static final class FlatDarkScrollBarUI extends BasicScrollBarUI {

        @Override
        protected void configureScrollBarColors() {
            thumbColor = BORDER_SUBTLE;
            trackColor = BG_MAIN;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return zeroButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return zeroButton();
        }

        private static JButton zeroButton() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setMinimumSize(new Dimension(0, 0));
            b.setMaximumSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
            g.setColor(BG_MAIN);
            g.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
            if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(isThumbRollover() ? TEXT_SECONDARY : BORDER_SUBTLE);
                g2.fillRoundRect(thumbBounds.x + 2, thumbBounds.y + 2,
                        Math.max(4, thumbBounds.width - 4), Math.max(4, thumbBounds.height - 4), 6, 6);
            } finally {
                g2.dispose();
            }
        }
    }

    private static final class FlatCheckBoxIcon implements Icon {

        private final boolean checked;

        FlatCheckBoxIcon(boolean checked) {
            this.checked = checked;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean enabled = c.isEnabled();
                if (checked) {
                    g2.setColor(enabled ? GOLD_ACCENT : BORDER_SUBTLE);
                    g2.fillRoundRect(x, y, 16, 16, 4, 4);
                    g2.setColor(BG_MAIN);
                    g2.drawLine(x + 4, y + 8, x + 7, y + 11);
                    g2.drawLine(x + 7, y + 11, x + 12, y + 5);
                    g2.drawLine(x + 4, y + 9, x + 7, y + 12);
                    g2.drawLine(x + 7, y + 12, x + 12, y + 6);
                } else {
                    g2.setColor(enabled ? BG_INPUT : BG_INPUT_READONLY);
                    g2.fillRoundRect(x, y, 16, 16, 4, 4);
                    g2.setColor(enabled ? BORDER_SUBTLE : BTN_DISABLED_FG);
                    g2.drawRoundRect(x, y, 15, 15, 4, 4);
                }
            } finally {
                g2.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }
    }

    private static final class DarkCalendarDialog extends JDialog {

        private static final long serialVersionUID = 1L;
        private static final String[] WEEKDAY_HEADERS = {"Lu", "Ma", "Mi", "Ju", "Vi", "Sa", "Do"};

        private final LocalDate selectedDate;
        private final java.util.function.Consumer<LocalDate> onDateSelected;
        private YearMonth displayedMonth;
        private JLabel lblMonthYear;
        private JPanel pnlDaysGrid;

        DarkCalendarDialog(Window owner, LocalDate initialDate, java.util.function.Consumer<LocalDate> onDateSelected) {
            super(owner, "Seleccionar fecha", ModalityType.APPLICATION_MODAL);
            this.selectedDate = (initialDate != null) ? initialDate : LocalDate.now();
            this.displayedMonth = YearMonth.from(this.selectedDate);
            this.onDateSelected = onDateSelected;
            initDialog();
        }

        private void initDialog() {
            applyWindowIcon(this);
            setResizable(false);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);

            JPanel root = new JPanel(new BorderLayout(0, 8));
            root.setBackground(BG_CARD);
            root.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                    BorderFactory.createEmptyBorder(10, 12, 10, 12)
            ));

            // Header with previous/next month navigation
            JPanel header = new JPanel(new BorderLayout(6, 0));
            header.setOpaque(false);

            JButton btnPrev = createSecondaryButton("<");
            btnPrev.setMargin(new Insets(4, 10, 4, 10));
            btnPrev.setToolTipText("Mes anterior");
            btnPrev.addActionListener(e -> {
                displayedMonth = displayedMonth.minusMonths(1);
                rebuildCalendarGrid();
            });

            JButton btnNext = createSecondaryButton(">");
            btnNext.setMargin(new Insets(4, 10, 4, 10));
            btnNext.setToolTipText("Mes siguiente");
            btnNext.addActionListener(e -> {
                displayedMonth = displayedMonth.plusMonths(1);
                rebuildCalendarGrid();
            });

            lblMonthYear = new JLabel("", SwingConstants.CENTER);
            lblMonthYear.setFont(FONT_SUBTITLE);
            lblMonthYear.setForeground(TEXT_PRIMARY);

            header.add(btnPrev, BorderLayout.WEST);
            header.add(lblMonthYear, BorderLayout.CENTER);
            header.add(btnNext, BorderLayout.EAST);

            // Weekday header + day grid
            JPanel center = new JPanel(new BorderLayout(0, 4));
            center.setOpaque(false);

            JPanel weekdays = new JPanel(new GridLayout(1, 7, 4, 4));
            weekdays.setOpaque(false);
            for (String dayName : WEEKDAY_HEADERS) {
                JLabel lbl = new JLabel(dayName, SwingConstants.CENTER);
                lbl.setFont(FONT_SMALL_BOLD);
                lbl.setForeground(TEXT_SECONDARY);
                lbl.setPreferredSize(new Dimension(36, 22));
                weekdays.add(lbl);
            }

            pnlDaysGrid = new JPanel(new GridLayout(6, 7, 4, 4));
            pnlDaysGrid.setOpaque(false);

            center.add(weekdays, BorderLayout.NORTH);
            center.add(pnlDaysGrid, BorderLayout.CENTER);

            // Footer with "Hoy" and "Cancelar"
            JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            footer.setOpaque(false);

            JButton btnToday = createPrimaryButton("Hoy");
            btnToday.addActionListener(e -> {
                if (onDateSelected != null) {
                    onDateSelected.accept(LocalDate.now());
                }
                dispose();
            });

            JButton btnCancel = createSecondaryButton("Cancelar");
            btnCancel.addActionListener(e -> dispose());

            footer.add(btnToday);
            footer.add(btnCancel);

            root.add(header, BorderLayout.NORTH);
            root.add(center, BorderLayout.CENTER);
            root.add(footer, BorderLayout.SOUTH);

            setContentPane(root);
            getRootPane().registerKeyboardAction(
                    e -> dispose(),
                    KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                    JComponent.WHEN_IN_FOCUSED_WINDOW
            );

            rebuildCalendarGrid();
            pack();
        }

        private void rebuildCalendarGrid() {
            Locale esLocale = Locale.of("es", "EC");
            String monthName = displayedMonth.getMonth().getDisplayName(TextStyle.FULL, esLocale);
            if (monthName != null && !monthName.isEmpty()) {
                monthName = Character.toUpperCase(monthName.charAt(0)) + monthName.substring(1);
            }
            lblMonthYear.setText(monthName + " " + displayedMonth.getYear());

            pnlDaysGrid.removeAll();
            LocalDate firstOfMonth = displayedMonth.atDay(1);
            int leadingBlanks = firstOfMonth.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();
            int daysInMonth = displayedMonth.lengthOfMonth();
            LocalDate today = LocalDate.now();

            for (int i = 0; i < leadingBlanks; i++) {
                JLabel spacer = new JLabel("");
                spacer.setPreferredSize(new Dimension(36, 30));
                pnlDaysGrid.add(spacer);
            }

            for (int day = 1; day <= daysInMonth; day++) {
                LocalDate cellDate = displayedMonth.atDay(day);
                JButton btnDay = new JButton(String.valueOf(day));
                btnDay.setPreferredSize(new Dimension(36, 30));
                if (cellDate.equals(selectedDate)) {
                    stylePrimaryButton(btnDay);
                    btnDay.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(BTN_PRIMARY_BORDER, 1),
                            BorderFactory.createEmptyBorder(2, 2, 2, 2)
                    ));
                } else {
                    styleSecondaryButton(btnDay);
                    Color borderCol = cellDate.equals(today) ? GOLD_ACCENT : BORDER_SUBTLE;
                    btnDay.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(borderCol, 1),
                            BorderFactory.createEmptyBorder(2, 2, 2, 2)
                    ));
                }
                btnDay.addActionListener(e -> {
                    if (onDateSelected != null) {
                        onDateSelected.accept(cellDate);
                    }
                    dispose();
                });
                pnlDaysGrid.add(btnDay);
            }

            int totalCells = leadingBlanks + daysInMonth;
            for (int i = totalCells; i < 42; i++) {
                JLabel spacer = new JLabel("");
                spacer.setPreferredSize(new Dimension(36, 30));
                pnlDaysGrid.add(spacer);
            }

            pnlDaysGrid.revalidate();
            pnlDaysGrid.repaint();
        }
    }

    /**
     * Non-interactive transparent overlay rendering {@code logo_tja.png}
     * centered at low opacity without blocking mouse or keyboard input.
     */
    private static final class LogoWatermarkPane extends JComponent {

        private static final long serialVersionUID = 1L;

        private final JFrame ownerFrame;
        private float opacity;
        private int cachedBucketSize = -1;
        private BufferedImage cachedScaledWatermark;

        private LogoWatermarkPane(JFrame ownerFrame, float opacity) {
            this.ownerFrame = ownerFrame;
            this.opacity = opacity;
            setOpaque(false);
            setFocusable(false);
        }

        private void setWatermarkOpacity(float opacity) {
            if (Math.abs(this.opacity - opacity) > 0.001f) {
                this.opacity = opacity;
                repaint();
            }
        }

        @Override
        public boolean contains(int x, int y) {
            return false;
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            int topOffset = (ownerFrame != null && ownerFrame.getJMenuBar() != null)
                    ? ownerFrame.getJMenuBar().getHeight()
                    : 0;
            int bodyHeight = Math.max(1, h - topOffset);
            int rawTarget = (int) Math.round(Math.min(w, bodyHeight) * 0.56);
            int clamped = Math.max(140, Math.min(440, rawTarget));
            int bucketSize = Math.max(144, (clamped / 24) * 24);

            if (bucketSize != cachedBucketSize) {
                cachedBucketSize = bucketSize;
                cachedScaledWatermark = loadTransparentLogoImage(null, bucketSize, bucketSize);
            }
            if (cachedScaledWatermark == null) {
                return;
            }

            int imgW = cachedScaledWatermark.getWidth();
            int imgH = cachedScaledWatermark.getHeight();
            int x = (w - imgW) / 2;
            int y = topOffset + ((bodyHeight - imgH) / 2);

            Rectangle clip = g.getClipBounds();
            if (clip != null && !clip.intersects(x, y, imgW, imgH)) {
                return;
            }

            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity));
                g2.drawImage(cachedScaledWatermark, x, y, null);
            } finally {
                g2.dispose();
            }
        }
    }
}
