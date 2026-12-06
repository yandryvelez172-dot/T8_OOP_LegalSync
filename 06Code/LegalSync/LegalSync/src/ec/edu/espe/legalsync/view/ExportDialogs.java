package ec.edu.espe.legalsync.view;

import java.awt.AWTError;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dialog;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Centralized native file-dialog and post-export notification utility for the
 * LegalSync desktop GUI. Uses {@link FileDialog} in {@code SAVE}/{@code LOAD}
 * modes with {@link Preferences}-backed folder memory, safe {@link JFileChooser}
 * fallback, extension normalization with overwrite confirmation, and a unified
 * post-export action dialog.
 *
 * @author CodeLex Team, ESPE
 */
public final class ExportDialogs {

    private static final String PREF_LAST_EXPORT_DIR = "lastExportDirectory";
    private static final String PREF_LAST_OPEN_DIR = "lastOpenDirectory";

    private static final String BTN_SHOW_IN_FOLDER = "Mostrar en carpeta";
    private static final String BTN_OPEN_FILE = "Abrir archivo";
    private static final String BTN_CLOSE = "Cerrar";

    private ExportDialogs() {
    }

    /**
     * Prompts the user to choose a destination {@code .pdf} file using the
     * native OS save dialog (with styled {@link JFileChooser} fallback).
     *
     * @param parent parent Swing component
     * @param dialogTitle Spanish dialog title
     * @param suggestedFileName default file name (e.g. {@code Reporte.pdf})
     * @return chosen normalized {@link Path}, or {@code null} if cancelled
     */
    public static Path chooseSavePdfFile(Component parent, String dialogTitle, String suggestedFileName) {
        return chooseSaveFile(parent, dialogTitle, suggestedFileName, "pdf", "Documentos PDF (*.pdf)");
    }

    /**
     * Prompts the user to choose a destination {@code .csv} file using the
     * native OS save dialog (with styled {@link JFileChooser} fallback).
     *
     * @param parent parent Swing component
     * @param dialogTitle Spanish dialog title
     * @param suggestedFileName default file name (e.g. {@code Reporte.csv})
     * @return chosen normalized {@link Path}, or {@code null} if cancelled
     */
    public static Path chooseSaveCsvFile(Component parent, String dialogTitle, String suggestedFileName) {
        return chooseSaveFile(parent, dialogTitle, suggestedFileName, "csv", "Archivos CSV (*.csv)");
    }

    /**
     * Prompts the user to choose a destination file in {@link FileDialog#SAVE}
     * mode, ensuring the required extension without duplication, confirming
     * overwrite when appending the extension yields an existing file, and
     * remembering the selected folder in {@link Preferences}.
     *
     * @param parent parent Swing component
     * @param dialogTitle Spanish dialog title
     * @param suggestedFileName initial suggested file name
     * @param requiredExtension required extension (with or without leading dot)
     * @param filterDescription description used by the {@link JFileChooser} fallback
     * @return chosen normalized {@link Path}, or {@code null} if cancelled
     */
    public static Path chooseSaveFile(
            Component parent,
            String dialogTitle,
            String suggestedFileName,
            String requiredExtension,
            String filterDescription) {

        String dotExt = normalizeDotExtension(requiredExtension);
        String cleanExt = dotExt.isEmpty() ? "" : dotExt.substring(1);
        String defaultFileName = ensureExtensionOnFileName(suggestedFileName, dotExt);
        Path initialDir = resolveInitialDirectory(PREF_LAST_EXPORT_DIR, null);

        if (!GraphicsEnvironment.isHeadless()) {
            boolean nativeShown = false;
            try {
                FileDialog dialog = createNativeFileDialog(parent, dialogTitle, FileDialog.SAVE);
                try {
                    if (initialDir != null) {
                        dialog.setDirectory(initialDir.toString());
                    }
                    if (!defaultFileName.isEmpty()) {
                        dialog.setFile(defaultFileName);
                    }
                    dialog.setVisible(true);
                    nativeShown = true;

                    String chosenFile = dialog.getFile();
                    String chosenDir = dialog.getDirectory();
                    if (chosenFile == null || chosenFile.trim().isEmpty()) {
                        return null;
                    }

                    Path rawPath = (chosenDir != null && !chosenDir.isEmpty())
                            ? Path.of(chosenDir, chosenFile)
                            : Path.of(chosenFile);

                    boolean hadExtension = hasExtensionIgnoreCase(rawPath, dotExt);
                    Path finalPath = ensureExtensionOnPath(rawPath, dotExt);

                    if (!hadExtension && Files.exists(finalPath)) {
                        if (!confirmOverwrite(parent, finalPath)) {
                            return null;
                        }
                    }

                    rememberDirectory(PREF_LAST_EXPORT_DIR, finalPath.toAbsolutePath().getParent());
                    return finalPath;
                } finally {
                    dialog.dispose();
                }
            } catch (Exception | AWTError ignored) {
                if (nativeShown) {
                    return null;
                }
                // Fall back to styled Swing JFileChooser
            }
        }

        return chooseSaveWithSwingChooser(
                parent, dialogTitle, initialDir, defaultFileName, dotExt, cleanExt, filterDescription);
    }

    /**
     * Prompts the user to select an existing local file in {@link FileDialog#LOAD}
     * mode, remembering the chosen folder in {@link Preferences} and falling
     * back to a styled {@link JFileChooser} if needed.
     *
     * @param parent parent Swing component
     * @param dialogTitle Spanish dialog title
     * @param currentSelection optional current path used to pre-populate the directory
     * @return selected {@link Path}, or {@code null} if cancelled
     */
    public static Path chooseOpenFile(Component parent, String dialogTitle, Path currentSelection) {
        Path initialDir = resolveDirectoryFromSelection(currentSelection);
        if (initialDir == null) {
            initialDir = resolveInitialDirectory(PREF_LAST_OPEN_DIR, PREF_LAST_EXPORT_DIR);
        }

        if (!GraphicsEnvironment.isHeadless()) {
            boolean nativeShown = false;
            try {
                FileDialog dialog = createNativeFileDialog(parent, dialogTitle, FileDialog.LOAD);
                try {
                    if (initialDir != null) {
                        dialog.setDirectory(initialDir.toString());
                    }
                    if (currentSelection != null
                            && !Files.isDirectory(currentSelection)
                            && currentSelection.getFileName() != null) {
                        dialog.setFile(currentSelection.getFileName().toString());
                    }
                    dialog.setVisible(true);
                    nativeShown = true;

                    String chosenFile = dialog.getFile();
                    String chosenDir = dialog.getDirectory();
                    if (chosenFile == null || chosenFile.trim().isEmpty()) {
                        return null;
                    }

                    Path selectedPath = (chosenDir != null && !chosenDir.isEmpty())
                            ? Path.of(chosenDir, chosenFile)
                            : Path.of(chosenFile);

                    rememberDirectory(PREF_LAST_OPEN_DIR, selectedPath.toAbsolutePath().getParent());
                    return selectedPath;
                } finally {
                    dialog.dispose();
                }
            } catch (Exception | AWTError ignored) {
                if (nativeShown) {
                    return null;
                }
                // Fall back to styled Swing JFileChooser
            }
        }

        return chooseOpenWithSwingChooser(parent, dialogTitle, initialDir, currentSelection);
    }

    /**
     * Displays the unified post-export confirmation dialog after a file has
     * been written successfully, offering {@code Mostrar en carpeta} (default),
     * {@code Abrir archivo}, and {@code Cerrar}.
     *
     * @param parent parent Swing component
     * @param exportedFile path of the successfully written file
     */
    public static void showExportSuccessDialog(Component parent, Path exportedFile) {
        if (exportedFile == null) {
            return;
        }
        Path absoluteFile = exportedFile.toAbsolutePath().normalize();
        String fileName = absoluteFile.getFileName() != null
                ? absoluteFile.getFileName().toString()
                : absoluteFile.toString();
        Path parentFolder = absoluteFile.getParent();

        StringBuilder msg = new StringBuilder();
        msg.append("El archivo se guardó correctamente.\n\n");
        msg.append("Archivo:\n").append(fileName);
        if (parentFolder != null) {
            msg.append("\n\nCarpeta:\n").append(parentFolder);
        }

        JTextArea messageArea = createWrappedMessageArea(msg.toString());
        Object[] options = {BTN_SHOW_IN_FOLDER, BTN_OPEN_FILE, BTN_CLOSE};

        int choice = JOptionPane.showOptionDialog(
                parent,
                messageArea,
                "Exportación completada",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.INFORMATION_MESSAGE,
                null,
                options,
                options[0]
        );

        if (choice == 0) {
            revealFileInFolder(parent, absoluteFile);
        } else if (choice == 1) {
            openExportedFile(parent, absoluteFile);
        }
    }

    private static Path chooseSaveWithSwingChooser(
            Component parent,
            String dialogTitle,
            Path initialDir,
            String defaultFileName,
            String dotExt,
            String cleanExt,
            String filterDescription) {

        JFileChooser chooser = (initialDir != null)
                ? new JFileChooser(initialDir.toFile())
                : new JFileChooser();
        chooser.setDialogTitle(dialogTitle);
        if (!cleanExt.isEmpty()) {
            String desc = (filterDescription != null && !filterDescription.isEmpty())
                    ? filterDescription
                    : "Archivos (*." + cleanExt + ")";
            chooser.setFileFilter(new FileNameExtensionFilter(desc, cleanExt));
        }
        if (!defaultFileName.isEmpty()) {
            File target = (initialDir != null)
                    ? initialDir.resolve(defaultFileName).toFile()
                    : new File(defaultFileName);
            chooser.setSelectedFile(target);
        }

        int choice = chooser.showSaveDialog(parent);
        if (choice != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) {
            return null;
        }

        Path finalPath = ensureExtensionOnPath(chooser.getSelectedFile().toPath(), dotExt);
        if (Files.exists(finalPath) && !confirmOverwrite(parent, finalPath)) {
            return null;
        }

        rememberDirectory(PREF_LAST_EXPORT_DIR, finalPath.toAbsolutePath().getParent());
        return finalPath;
    }

    private static Path chooseOpenWithSwingChooser(
            Component parent,
            String dialogTitle,
            Path initialDir,
            Path currentSelection) {

        JFileChooser chooser = (initialDir != null)
                ? new JFileChooser(initialDir.toFile())
                : new JFileChooser();
        chooser.setDialogTitle(dialogTitle);
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        if (currentSelection != null && Files.exists(currentSelection)) {
            chooser.setSelectedFile(currentSelection.toFile());
        }

        int result = chooser.showOpenDialog(parent);
        if (result != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) {
            return null;
        }

        Path selectedPath = chooser.getSelectedFile().toPath();
        rememberDirectory(PREF_LAST_OPEN_DIR, selectedPath.toAbsolutePath().getParent());
        return selectedPath;
    }

    private static FileDialog createNativeFileDialog(Component parent, String title, int mode) {
        Window owner = resolveOwnerWindow(parent);
        if (owner instanceof Frame frame) {
            return new FileDialog(frame, title, mode);
        }
        if (owner instanceof Dialog dialog) {
            return new FileDialog(dialog, title, mode);
        }
        return new FileDialog((Frame) null, title, mode);
    }

    private static Window resolveOwnerWindow(Component parent) {
        if (parent instanceof Window window) {
            return window;
        }
        return (parent != null) ? SwingUtilities.getWindowAncestor(parent) : null;
    }

    private static boolean confirmOverwrite(Component parent, Path existingFile) {
        String name = existingFile.getFileName() != null
                ? existingFile.getFileName().toString()
                : existingFile.toString();
        return SwingTheme.confirm(
                parent,
                "Confirmar sobrescritura",
                "El archivo \"" + name + "\" ya existe en la carpeta seleccionada.\n\n"
                + "¿Desea sobrescribirlo?"
        );
    }

    private static void revealFileInFolder(Component parent, Path file) {
        if (Desktop.isDesktopSupported()) {
            Desktop desktop = Desktop.getDesktop();
            if (desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR)) {
                try {
                    desktop.browseFileDirectory(file.toFile());
                    return;
                } catch (Exception ignored) {
                    // Fall through to Windows Explorer or parent folder fallback
                }
            }
        }

        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (osName.contains("win")) {
            try {
                new ProcessBuilder("explorer.exe", "/select," + file.toAbsolutePath().toString()).start();
                return;
            } catch (Exception ignored) {
                // Fall through to opening parent directory
            }
        }

        Path parentDir = file.toAbsolutePath().getParent();
        if (parentDir != null && Files.isDirectory(parentDir) && Desktop.isDesktopSupported()) {
            Desktop desktop = Desktop.getDesktop();
            if (desktop.isSupported(Desktop.Action.OPEN)) {
                try {
                    desktop.open(parentDir.toFile());
                    return;
                } catch (Exception ignored) {
                    // Fall through to friendly message
                }
            }
        }

        showFriendlyPathFallback(
                parent,
                "Ubicación del archivo",
                "No se pudo abrir la carpeta automáticamente.\n\n"
                + "El archivo se encuentra guardado en:\n"
                + file.toAbsolutePath()
        );
    }

    private static void openExportedFile(Component parent, Path file) {
        if (Desktop.isDesktopSupported()) {
            Desktop desktop = Desktop.getDesktop();
            if (desktop.isSupported(Desktop.Action.OPEN)) {
                try {
                    desktop.open(file.toFile());
                    return;
                } catch (Exception ignored) {
                    // Fall through to friendly message
                }
            }
        }

        showFriendlyPathFallback(
                parent,
                "No se pudo abrir el archivo",
                "No se pudo abrir el archivo automáticamente con la aplicación predeterminada.\n\n"
                + "Puede abrirlo manualmente desde:\n"
                + file.toAbsolutePath()
        );
    }

    private static void showFriendlyPathFallback(Component parent, String title, String message) {
        JTextArea area = createWrappedMessageArea(message);
        JOptionPane.showMessageDialog(parent, area, title, JOptionPane.INFORMATION_MESSAGE);
    }

    private static JTextArea createWrappedMessageArea(String text) {
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(SwingTheme.FONT_BODY);
        area.setForeground(SwingTheme.TEXT_PRIMARY);
        area.setColumns(44);
        area.setBorder(BorderFactory.createEmptyBorder(2, 0, 4, 0));
        area.setSize(420, Short.MAX_VALUE);
        area.setPreferredSize(area.getPreferredSize());
        return area;
    }

    private static Path resolveInitialDirectory(String primaryPrefKey, String secondaryPrefKey) {
        Path fromPrimary = readDirectoryPreference(primaryPrefKey);
        if (fromPrimary != null) {
            return fromPrimary;
        }
        if (secondaryPrefKey != null) {
            Path fromSecondary = readDirectoryPreference(secondaryPrefKey);
            if (fromSecondary != null) {
                return fromSecondary;
            }
        }

        String userHome = System.getProperty("user.home");
        if (userHome != null && !userHome.trim().isEmpty()) {
            Path home = Path.of(userHome);
            Path documents = home.resolve("Documents");
            if (Files.isDirectory(documents)) {
                return documents;
            }
            Path desktop = home.resolve("Desktop");
            if (Files.isDirectory(desktop)) {
                return desktop;
            }
            if (Files.isDirectory(home)) {
                return home;
            }
        }
        return Path.of(".").toAbsolutePath().normalize();
    }

    private static Path resolveDirectoryFromSelection(Path selection) {
        if (selection == null) {
            return null;
        }
        if (Files.isDirectory(selection)) {
            return selection;
        }
        Path parent = selection.toAbsolutePath().getParent();
        if (parent != null && Files.isDirectory(parent)) {
            return parent;
        }
        return null;
    }

    private static Path readDirectoryPreference(String key) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        try {
            Preferences prefs = Preferences.userNodeForPackage(ExportDialogs.class);
            String saved = prefs.get(key, "");
            if (saved != null && !saved.trim().isEmpty()) {
                Path dir = Path.of(saved.trim());
                if (Files.isDirectory(dir)) {
                    return dir;
                }
            }
        } catch (Exception ignored) {
            // Ignore preference store access failures
        }
        return null;
    }

    private static void rememberDirectory(String key, Path directory) {
        if (key == null || key.isEmpty() || directory == null || !Files.isDirectory(directory)) {
            return;
        }
        try {
            Preferences prefs = Preferences.userNodeForPackage(ExportDialogs.class);
            prefs.put(key, directory.toAbsolutePath().normalize().toString());
        } catch (Exception ignored) {
            // Ignore preference store write failures
        }
    }

    private static String normalizeDotExtension(String extension) {
        if (extension == null) {
            return "";
        }
        String trimmed = extension.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        return trimmed.startsWith(".") ? trimmed.toLowerCase(Locale.ROOT) : "." + trimmed.toLowerCase(Locale.ROOT);
    }

    private static String ensureExtensionOnFileName(String fileName, String dotExt) {
        if (fileName == null || fileName.trim().isEmpty()) {
            return "";
        }
        String trimmed = fileName.trim();
        if (dotExt.isEmpty() || trimmed.toLowerCase(Locale.ROOT).endsWith(dotExt)) {
            return trimmed;
        }
        return trimmed + dotExt;
    }

    private static boolean hasExtensionIgnoreCase(Path path, String dotExt) {
        if (path == null || dotExt.isEmpty() || path.getFileName() == null) {
            return true;
        }
        return path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(dotExt);
    }

    private static Path ensureExtensionOnPath(Path path, String dotExt) {
        if (path == null || dotExt.isEmpty() || path.getFileName() == null) {
            return path;
        }
        String name = path.getFileName().toString();
        if (name.toLowerCase(Locale.ROOT).endsWith(dotExt)) {
            return path;
        }
        return path.resolveSibling(name + dotExt);
    }
}
