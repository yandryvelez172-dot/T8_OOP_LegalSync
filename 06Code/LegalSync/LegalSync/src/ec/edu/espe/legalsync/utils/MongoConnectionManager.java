package ec.edu.espe.legalsync.utils;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.MongoException;
import com.mongodb.ServerApi;
import com.mongodb.ServerApiVersion;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import ec.edu.espe.legalsync.exception.PersistenceException;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import org.bson.Document;

/**
 * Manages the MongoDB Atlas client lifecycle using {@link ServerApiVersion#V1}.
 * Resolves connection credentials using a portable three-tier cascade:
 * <ol>
 *   <li>Environment variable {@code LEGALSYNC_MONGO_URI} (and optional {@code LEGALSYNC_MONGO_DB}).</li>
 *   <li>User profile file {@code <user.home>/.legalsync/mongo.properties}.</li>
 *   <li>Project-relative local ignored file {@code config/mongo.properties}.</li>
 * </ol>
 *
 * @author CodeLex Team, ESPE
 */
public class MongoConnectionManager implements AutoCloseable {

    public static final String ENV_MONGO_URI = "LEGALSYNC_MONGO_URI";
    public static final String ENV_MONGO_DATABASE = "LEGALSYNC_MONGO_DB";
    public static final String USER_CONFIG_DIRECTORY = ".legalsync";
    public static final String CONFIG_DIRECTORY = "config";
    public static final String CONFIG_FILE_NAME = "mongo.properties";
    public static final String PROP_URI = "mongodb.uri";
    public static final String PROP_DATABASE = "mongodb.database";
    public static final String DEFAULT_DATABASE = "legalsync_db";

    private static final int CONNECT_TIMEOUT_SECONDS = 10;
    private static final int SOCKET_TIMEOUT_SECONDS = 15;
    private static final int SERVER_SELECTION_TIMEOUT_SECONDS = 10;

    private final String connectionUri;
    private final String databaseName;
    private final String configSource;
    private MongoClient mongoClient;

    public MongoConnectionManager() throws PersistenceException {
        this(Path.of(""));
    }

    public MongoConnectionManager(Path baseDirectory) throws PersistenceException {
        this(baseDirectory, getDefaultUserPropertiesPath());
    }

    MongoConnectionManager(Path baseDirectory, Path userPropertiesPath) throws PersistenceException {
        this(baseDirectory, userPropertiesPath,
                System.getenv(ENV_MONGO_URI), System.getenv(ENV_MONGO_DATABASE));
    }

    MongoConnectionManager(Path baseDirectory, Path userPropertiesPath,
            String envUri, String envDb) throws PersistenceException {
        Path safeBase = (baseDirectory != null) ? baseDirectory : Path.of("");
        ConfigResolution resolution = resolveConfiguration(safeBase, userPropertiesPath, envUri, envDb);
        if (!isUsableUri(resolution.uri())) {
            Path resolvedUserPath = (userPropertiesPath != null)
                    ? userPropertiesPath
                    : getDefaultUserPropertiesPath();
            throw new PersistenceException("ERR-MONGO-CONFIG",
                    "No se encontró una cadena de conexión válida de MongoDB Atlas. "
                    + "Configure la variable de entorno " + ENV_MONGO_URI
                    + ", el archivo de usuario " + resolvedUserPath
                    + " o el archivo del proyecto "
                    + safeBase.resolve(CONFIG_DIRECTORY).resolve(CONFIG_FILE_NAME) + ".");
        }
        this.connectionUri = resolution.uri();
        this.databaseName = resolution.databaseName();
        this.configSource = resolution.source();
    }

    public MongoConnectionManager(String connectionUri, String databaseName) throws PersistenceException {
        if (!isUsableUri(connectionUri)) {
            throw new PersistenceException("ERR-MONGO-CONFIG",
                    "La cadena de conexión de MongoDB Atlas no es válida.");
        }
        this.connectionUri = connectionUri.trim();
        this.databaseName = normalizeDatabaseName(databaseName);
        this.configSource = "direct-parameter";
    }

    /**
     * Returns the default portable user-profile properties path:
     * {@code <user.home>/.legalsync/mongo.properties}.
     *
     * @return default user properties file path
     */
    public static Path getDefaultUserPropertiesPath() {
        String userHome = System.getProperty("user.home", "");
        return Path.of(userHome, USER_CONFIG_DIRECTORY, CONFIG_FILE_NAME);
    }

    public static boolean isConfigured(Path baseDirectory) {
        return isConfigured(baseDirectory, getDefaultUserPropertiesPath());
    }

    static boolean isConfigured(Path baseDirectory, Path userPropertiesPath) {
        return isConfigured(baseDirectory, userPropertiesPath,
                System.getenv(ENV_MONGO_URI), System.getenv(ENV_MONGO_DATABASE));
    }

    static boolean isConfigured(Path baseDirectory, Path userPropertiesPath,
            String envUri, String envDb) {
        Path safeBase = (baseDirectory != null) ? baseDirectory : Path.of("");
        ConfigResolution resolution = resolveConfiguration(safeBase, userPropertiesPath, envUri, envDb);
        return isUsableUri(resolution.uri());
    }

    /**
     * Validates the provided URI, creates a temporary connection manager,
     * executes a live {@code ping} against MongoDB Atlas, and closes all
     * resources via {@code try-with-resources}.
     *
     * @param uri          MongoDB Atlas connection string
     * @param databaseName target database name (defaults to {@link #DEFAULT_DATABASE})
     * @return {@code true} if the cluster responded cleanly to ping
     * @throws PersistenceException if the URI is unusable or the cluster cannot be reached
     */
    public static boolean testConnection(String uri, String databaseName) throws PersistenceException {
        if (!isUsableUri(uri)) {
            throw new PersistenceException("ERR-MONGO-CONFIG",
                    "La cadena de conexión de MongoDB Atlas no es válida. "
                    + "Debe comenzar con mongodb+srv:// o mongodb:// y no contener marcadores de ejemplo.");
        }
        try (MongoConnectionManager tempManager = new MongoConnectionManager(uri, databaseName)) {
            return tempManager.ping();
        }
    }

    /**
     * Validates and persists MongoDB Atlas connection properties into the
     * portable user profile file {@code <user.home>/.legalsync/mongo.properties}.
     *
     * @param uri          MongoDB Atlas connection string
     * @param databaseName target database name (defaults to {@link #DEFAULT_DATABASE})
     * @return path where the properties file was saved
     * @throws PersistenceException if the URI is unusable or the file cannot be written
     */
    public static Path saveUserProperties(String uri, String databaseName) throws PersistenceException {
        return saveUserProperties(uri, databaseName, getDefaultUserPropertiesPath());
    }

    static Path saveUserProperties(String uri, String databaseName, Path targetPropertiesPath)
            throws PersistenceException {
        if (!isUsableUri(uri)) {
            throw new PersistenceException("ERR-MONGO-CONFIG",
                    "La cadena de conexión de MongoDB Atlas no es válida. "
                    + "Debe comenzar con mongodb+srv:// o mongodb:// y no contener marcadores de ejemplo.");
        }
        if (targetPropertiesPath == null) {
            throw new PersistenceException("ERR-MONGO-SAVE-CONFIG",
                    "No se especificó una ruta válida para guardar la configuración de MongoDB Atlas.");
        }

        String cleanUri = uri.trim();
        String cleanDb = normalizeDatabaseName(databaseName);
        Properties props = new Properties();
        props.setProperty(PROP_URI, cleanUri);
        props.setProperty(PROP_DATABASE, cleanDb);

        try {
            Path parentDir = targetPropertiesPath.toAbsolutePath().getParent();
            if (parentDir != null && !Files.exists(parentDir)) {
                Files.createDirectories(parentDir);
            }
            try (Writer writer = Files.newBufferedWriter(targetPropertiesPath, StandardCharsets.UTF_8)) {
                props.store(writer, "LegalSync MongoDB Atlas user configuration");
            }
            return targetPropertiesPath;
        } catch (IOException e) {
            throw new PersistenceException("ERR-MONGO-SAVE-CONFIG",
                    "No se pudo guardar la configuración de MongoDB Atlas en "
                    + targetPropertiesPath + ": " + e.getMessage(), e);
        }
    }

    public synchronized MongoClient getClient() throws PersistenceException {
        if (mongoClient == null) {
            try {
                ServerApi serverApi = ServerApi.builder()
                        .version(ServerApiVersion.V1)
                        .build();
                MongoClientSettings settings = MongoClientSettings.builder()
                        .applyConnectionString(new ConnectionString(connectionUri))
                        .serverApi(serverApi)
                        .applyToClusterSettings(builder ->
                                builder.serverSelectionTimeout(SERVER_SELECTION_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                        .applyToSocketSettings(builder -> builder
                                .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                                .readTimeout(SOCKET_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                        .build();
                mongoClient = MongoClients.create(settings);
            } catch (IllegalArgumentException | MongoException e) {
                throw new PersistenceException("ERR-MONGO-CLIENT",
                        "No se pudo crear el cliente de conexión a MongoDB Atlas ("
                        + maskUriCredentials(connectionUri) + "): " + e.getMessage(), e);
            }
        }
        return mongoClient;
    }

    public MongoDatabase getDatabase() throws PersistenceException {
        return getClient().getDatabase(databaseName);
    }

    public boolean ping() throws PersistenceException {
        try {
            Document result = getDatabase().runCommand(new Document("ping", 1));
            Object okValue = result.get("ok");
            if (okValue instanceof Number num) {
                return num.doubleValue() >= 1.0;
            }
            return true;
        } catch (MongoException e) {
            throw new PersistenceException("ERR-MONGO-PING",
                    "No se pudo verificar la conexión (ping) con MongoDB Atlas en la base '"
                    + databaseName + "': " + e.getMessage(), e);
        }
    }

    public String getDatabaseName() {
        return databaseName;
    }

    public String getConfigSource() {
        return configSource;
    }

    public String getMaskedUri() {
        return maskUriCredentials(connectionUri);
    }

    @Override
    public synchronized void close() {
        if (mongoClient != null) {
            mongoClient.close();
            mongoClient = null;
        }
    }

    public static String maskUriCredentials(String uri) {
        if (uri == null || uri.isEmpty()) {
            return "";
        }
        int schemeEnd = uri.indexOf("://");
        int atIndex = uri.indexOf('@');
        if (schemeEnd > 0 && atIndex > schemeEnd) {
            String scheme = uri.substring(0, schemeEnd + 3);
            String hostPart = uri.substring(atIndex);
            return scheme + "***:***" + hostPart;
        }
        return uri;
    }

    static ConfigResolution resolveConfiguration(Path baseDirectory) {
        return resolveConfiguration(baseDirectory, getDefaultUserPropertiesPath(),
                System.getenv(ENV_MONGO_URI), System.getenv(ENV_MONGO_DATABASE));
    }

    static ConfigResolution resolveConfiguration(Path baseDirectory, Path userPropertiesPath,
            String envUri, String envDb) {
        // 1) Environment variables take highest precedence
        if (isUsableUri(envUri)) {
            return new ConfigResolution(envUri.trim(), normalizeDatabaseName(envDb), "env:" + ENV_MONGO_URI);
        }

        // 2) Portable user profile configuration: <user.home>/.legalsync/mongo.properties
        if (userPropertiesPath != null) {
            ConfigResolution userResolution = readPropertiesFile(userPropertiesPath);
            if (userResolution != null) {
                return userResolution;
            }
        }

        // 3) Project-relative local ignored file: <baseDirectory>/config/mongo.properties
        Path safeBase = (baseDirectory != null) ? baseDirectory : Path.of("");
        Path projectPropertiesPath = safeBase.resolve(CONFIG_DIRECTORY).resolve(CONFIG_FILE_NAME);
        ConfigResolution projectResolution = readPropertiesFile(projectPropertiesPath);
        if (projectResolution != null) {
            return projectResolution;
        }

        return new ConfigResolution("", DEFAULT_DATABASE, "none");
    }

    private static ConfigResolution readPropertiesFile(Path propertiesPath) {
        if (propertiesPath == null || !Files.isRegularFile(propertiesPath)) {
            return null;
        }
        Properties props = new Properties();
        try (Reader reader = Files.newBufferedReader(propertiesPath, StandardCharsets.UTF_8)) {
            props.load(reader);
            String fileUri = props.getProperty(PROP_URI, "").trim();
            String fileDb = normalizeDatabaseName(props.getProperty(PROP_DATABASE, DEFAULT_DATABASE));
            if (isUsableUri(fileUri)) {
                return new ConfigResolution(fileUri, fileDb, propertiesPath.toString());
            }
        } catch (IOException ignored) {
            // Treated as unconfigured if the properties file cannot be read
        }
        return null;
    }

    private static String normalizeDatabaseName(String databaseName) {
        return (databaseName != null && !databaseName.trim().isEmpty())
                ? databaseName.trim()
                : DEFAULT_DATABASE;
    }

    public static boolean isUsableUri(String uri) {
        if (uri == null) {
            return false;
        }
        String trimmed = uri.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        if (!(trimmed.startsWith("mongodb+srv://") || trimmed.startsWith("mongodb://"))) {
            return false;
        }
        return !trimmed.contains("<usuario>") && !trimmed.contains("<password>") && !trimmed.contains("<cluster>");
    }

    record ConfigResolution(String uri, String databaseName, String source) {
    }
}
