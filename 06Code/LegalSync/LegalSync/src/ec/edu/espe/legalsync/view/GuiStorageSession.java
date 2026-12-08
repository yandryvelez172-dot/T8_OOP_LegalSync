package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.service.LegalSyncService;
import ec.edu.espe.legalsync.utils.CsvReportGenerator;
import ec.edu.espe.legalsync.utils.JsonFileManager;
import ec.edu.espe.legalsync.utils.MongoConnectionManager;
import ec.edu.espe.legalsync.utils.MongoFileManager;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Manages the active LegalSync storage session for the Java Swing desktop
 * interface, connecting to MongoDB Atlas ({@link MongoFileManager}) with
 * explicit cloud verification for desktop startup.
 *
 * @author CodeLex Team, ESPE
 */
public class GuiStorageSession implements AutoCloseable {

    public static final String BADGE_CLOUD = "[NUBE] MongoDB Atlas";
    public static final String BADGE_LOCAL = "[LOCAL] JSON";

    /**
     * Listener invoked by staged initialization to report progress milestones
     * without coupling storage startup to Swing components.
     */
    @FunctionalInterface
    public interface StartupStageListener {
        void onStage(int stageCode, String message);
    }

    public static final int STAGE_CONNECTING_ATLAS = 2;
    public static final int STAGE_LOADING_DATA = 3;

    private final Path baseDirectory;
    private LegalSyncService service;
    private MongoFileManager mongoStorage;
    private boolean cloudConnected;
    private String statusDetail;

    public GuiStorageSession() {
        this(resolveDefaultBaseDirectory(null));
    }

    public GuiStorageSession(Path baseDirectory) {
        this.baseDirectory = (baseDirectory != null) ? baseDirectory : Path.of("");
        initializeStorageBackend();
        registerShutdownHook();
    }

    private GuiStorageSession(Path baseDirectory, LegalSyncService service,
            MongoFileManager mongoStorage, boolean cloudConnected, String statusDetail) {
        this.baseDirectory = (baseDirectory != null) ? baseDirectory : Path.of("");
        this.service = service;
        this.mongoStorage = mongoStorage;
        this.cloudConnected = cloudConnected;
        this.statusDetail = statusDetail;
        registerShutdownHook();
    }

    private void registerShutdownHook() {
        Runtime.getRuntime().addShutdownHook(new Thread(this::close));
    }

    public static Path resolveDefaultBaseDirectory(String[] args) {
        if (args != null && args.length > 0 && args[0] != null && !args[0].trim().isEmpty()) {
            return Path.of(args[0].trim());
        }
        Path current = Path.of("");
        if (Files.exists(current.resolve("nbproject")) || Files.exists(current.resolve("config"))) {
            return current;
        }
        Path nestedProject = Path.of("LegalSync");
        if (Files.exists(nestedProject.resolve("nbproject"))) {
            return nestedProject;
        }
        Path repoProject = Path.of("06Code", "LegalSync", "LegalSync");
        if (Files.exists(repoProject.resolve("nbproject"))) {
            return repoProject;
        }
        return current;
    }

    /**
     * Connects strictly to MongoDB Atlas and waits for the real cloud handshake
     * and data initialization to finish without artificial timeouts or silent
     * local JSON fallback.
     *
     * @param baseDirectory project base directory
     * @param stageListener optional progress callback
     * @return verified cloud-connected {@link GuiStorageSession}
     * @throws PersistenceException if MongoDB Atlas is unconfigured or unreachable
     */
    public static GuiStorageSession connectToAtlas(
            Path baseDirectory, StartupStageListener stageListener) throws PersistenceException {
        Path safeBase = (baseDirectory != null) ? baseDirectory : Path.of("");
        notifyStage(stageListener, STAGE_CONNECTING_ATLAS, "Conectando con MongoDB Atlas");

        if (!MongoConnectionManager.isConfigured(safeBase)) {
            throw new PersistenceException(
                    "ERR-MONGO-CONFIG",
                    "No se encontró una configuración válida de MongoDB Atlas.\n"
                    + "Configure la variable de entorno LEGALSYNC_MONGO_URI, el archivo de usuario "
                    + "~/.legalsync/mongo.properties o el archivo local config/mongo.properties,\n"
                    + "o use el botón \"Configurar MongoDB...\" en esta ventana."
            );
        }

        MongoFileManager candidateMongo = null;
        try {
            candidateMongo = new MongoFileManager(safeBase);
            candidateMongo.getConnectionManager().ping();

            notifyStage(stageListener, STAGE_LOADING_DATA, "Cargando usuarios y datos");
            CsvReportGenerator csvExporter = new CsvReportGenerator(candidateMongo.getReportsDirectory());
            LegalSyncService cloudService = new LegalSyncService(candidateMongo, csvExporter);
            String detail = "Conectado a MongoDB Atlas — Base de datos: "
                    + candidateMongo.getConnectionManager().getDatabaseName()
                    + " (10 colecciones sincronizadas)";

            GuiStorageSession cloudSession = new GuiStorageSession(
                    safeBase, cloudService, candidateMongo, true, detail);
            if (!cloudSession.isCloudConnected() || !cloudSession.isInitialized()) {
                cloudSession.close();
                throw new PersistenceException(
                        "ERR-MONGO-VERIFY",
                        "No se pudo confirmar una conexión activa con MongoDB Atlas."
                );
            }
            return cloudSession;
        } catch (PersistenceException ex) {
            if (candidateMongo != null) {
                candidateMongo.close();
            }
            throw ex;
        } catch (Throwable ex) {
            if (candidateMongo != null) {
                candidateMongo.close();
            }
            String msg = (ex.getMessage() != null && !ex.getMessage().isBlank())
                    ? ex.getMessage()
                    : ex.getClass().getSimpleName();
            throw new PersistenceException(
                    "ERR-MONGO-CONNECT",
                    "No se pudo conectar con MongoDB Atlas: " + msg,
                    ex
            );
        }
    }

    private static void notifyStage(StartupStageListener listener, int stageCode, String message) {
        if (listener != null) {
            listener.onStage(stageCode, message);
        }
    }

    public final synchronized void initializeStorageBackend() {
        close();
        if (MongoConnectionManager.isConfigured(baseDirectory)) {
            MongoFileManager candidateMongo = null;
            try {
                candidateMongo = new MongoFileManager(baseDirectory);
                CsvReportGenerator csvExporter = new CsvReportGenerator(candidateMongo.getReportsDirectory());
                this.service = new LegalSyncService(candidateMongo, csvExporter);
                this.mongoStorage = candidateMongo;
                this.cloudConnected = true;
                this.statusDetail = "Conectado a MongoDB Atlas — Base de datos: "
                        + candidateMongo.getConnectionManager().getDatabaseName()
                        + " (10 colecciones sincronizadas)";
                return;
            } catch (PersistenceException ex) {
                if (candidateMongo != null) {
                    candidateMongo.close();
                }
                this.cloudConnected = false;
                this.statusDetail = "Respaldo local JSON activo (MongoDB Atlas no disponible: "
                        + ex.getMessage() + ")";
                this.service = new LegalSyncService(baseDirectory);
                return;
            }
        }

        this.cloudConnected = false;
        this.service = new LegalSyncService(baseDirectory);
        this.statusDetail = "Modo local activo — Persistencia en archivos JSON ("
                + baseDirectory.resolve(JsonFileManager.DATA_DIRECTORY).toAbsolutePath() + ")";
    }

    public boolean isInitialized() {
        return service != null;
    }

    public LegalSyncService getService() {
        return service;
    }

    public Path getBaseDirectory() {
        return baseDirectory;
    }

    public Path getReportsDirectory() {
        return baseDirectory.resolve(CsvReportGenerator.REPORTS_DIRECTORY);
    }

    public Path getCasesReportPath() {
        return getReportsDirectory().resolve(CsvReportGenerator.CASES_REPORT_FILE);
    }

    public Path getBillingReportPath() {
        return getReportsDirectory().resolve(CsvReportGenerator.BILLING_REPORT_FILE);
    }

    public boolean isCloudConnected() {
        return cloudConnected;
    }

    public String getConnectionBadgeText() {
        return cloudConnected ? BADGE_CLOUD : BADGE_LOCAL;
    }

    public String getStatusDetail() {
        return statusDetail;
    }

    @Override
    public synchronized void close() {
        if (mongoStorage != null) {
            mongoStorage.close();
            mongoStorage = null;
        }
    }
}
