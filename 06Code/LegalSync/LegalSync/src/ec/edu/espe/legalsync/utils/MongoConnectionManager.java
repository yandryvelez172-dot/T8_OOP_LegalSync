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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import org.bson.Document;

/**
 * Manages the MongoDB Atlas client lifecycle using {@link ServerApiVersion#V1}.
 * Reads connection credentials securely from the environment variable
 * {@code LEGALSYNC_MONGO_URI} or, as a fallback, from the local ignored file
 * {@code config/mongo.properties}.
 *
 * @author CodeLex Team, ESPE
 */
public class MongoConnectionManager implements AutoCloseable {

    public static final String ENV_MONGO_URI = "LEGALSYNC_MONGO_URI";
    public static final String ENV_MONGO_DATABASE = "LEGALSYNC_MONGO_DB";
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
        Path safeBase = (baseDirectory != null) ? baseDirectory : Path.of("");
        ConfigResolution resolution = resolveConfiguration(safeBase);
        if (!isUsableUri(resolution.uri())) {
            throw new PersistenceException("ERR-MONGO-CONFIG",
                    "No se encontró una cadena de conexión válida de MongoDB Atlas. "
                    + "Configure la variable de entorno " + ENV_MONGO_URI
                    + " o el archivo " + safeBase.resolve(CONFIG_DIRECTORY).resolve(CONFIG_FILE_NAME) + ".");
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
        this.databaseName = (databaseName != null && !databaseName.trim().isEmpty())
                ? databaseName.trim()
                : DEFAULT_DATABASE;
        this.configSource = "direct-parameter";
    }

    public static boolean isConfigured(Path baseDirectory) {
        Path safeBase = (baseDirectory != null) ? baseDirectory : Path.of("");
        ConfigResolution resolution = resolveConfiguration(safeBase);
        return isUsableUri(resolution.uri());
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

    private static ConfigResolution resolveConfiguration(Path baseDirectory) {
        String envUri = System.getenv(ENV_MONGO_URI);
        String envDb = System.getenv(ENV_MONGO_DATABASE);
        if (isUsableUri(envUri)) {
            String db = (envDb != null && !envDb.trim().isEmpty()) ? envDb.trim() : DEFAULT_DATABASE;
            return new ConfigResolution(envUri.trim(), db, "env:" + ENV_MONGO_URI);
        }

        Path propertiesPath = baseDirectory.resolve(CONFIG_DIRECTORY).resolve(CONFIG_FILE_NAME);
        if (Files.exists(propertiesPath)) {
            Properties props = new Properties();
            try (Reader reader = Files.newBufferedReader(propertiesPath, StandardCharsets.UTF_8)) {
                props.load(reader);
                String fileUri = props.getProperty(PROP_URI, "").trim();
                String fileDb = props.getProperty(PROP_DATABASE, DEFAULT_DATABASE).trim();
                if (fileDb.isEmpty()) {
                    fileDb = DEFAULT_DATABASE;
                }
                if (isUsableUri(fileUri)) {
                    return new ConfigResolution(fileUri, fileDb, propertiesPath.toString());
                }
            } catch (IOException ignored) {
                // Handled as unconfigured if properties cannot be read
            }
        }
        return new ConfigResolution("", DEFAULT_DATABASE, "none");
    }

    private static boolean isUsableUri(String uri) {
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

    private record ConfigResolution(String uri, String databaseName, String source) {
    }
}
