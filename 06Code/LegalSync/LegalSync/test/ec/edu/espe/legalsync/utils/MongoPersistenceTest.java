package ec.edu.espe.legalsync.utils;

import com.google.gson.Gson;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.DeadlineType;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Evidence;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalAssistant;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.Secretary;
import ec.edu.espe.legalsync.model.User;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests for MongoDB Atlas configuration resolution, BSON/Gson entity
 * mapping (polymorphic User, CaseFile with 12-collection entities, java.time),
 * and conditional live Atlas ping/collection verification.
 *
 * @author CodeLex Team, ESPE
 */
public class MongoPersistenceTest {

    private Path tempDir;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("legalsync-mongo-test-");
    }

    @After
    public void tearDown() throws IOException {
        if (tempDir != null && Files.exists(tempDir)) {
            try (Stream<Path> walk = Files.walk(tempDir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // Best-effort cleanup
                    }
                });
            }
        }
    }

    @Test
    public void testConfigurationDetectsValidPropertiesAndRejectsPlaceholders() throws Exception {
        // Only assert unconfigured state when env variable is absent
        boolean envPresent = System.getenv(MongoConnectionManager.ENV_MONGO_URI) != null
                && !System.getenv(MongoConnectionManager.ENV_MONGO_URI).trim().isEmpty();

        Path configDir = tempDir.resolve(MongoConnectionManager.CONFIG_DIRECTORY);
        Files.createDirectories(configDir);
        Path propsFile = configDir.resolve(MongoConnectionManager.CONFIG_FILE_NAME);

        Files.writeString(propsFile,
                "mongodb.uri=mongodb+srv://<usuario>:<password>@<cluster>.mongodb.net/\n"
                + "mongodb.database=legalsync_db\n",
                StandardCharsets.UTF_8);
        if (!envPresent) {
            assertFalse(MongoConnectionManager.isConfigured(tempDir));
        }

        Files.writeString(propsFile,
                "mongodb.uri=mongodb+srv://testuser:secret123@cluster0.example.mongodb.net/?retryWrites=true\n"
                + "mongodb.database=legalsync_db\n",
                StandardCharsets.UTF_8);
        assertTrue(MongoConnectionManager.isConfigured(tempDir));

        try (MongoConnectionManager manager = new MongoConnectionManager(tempDir)) {
            assertEquals("legalsync_db", manager.getDatabaseName());
            assertFalse(manager.getMaskedUri().contains("secret123"));
        }
    }

    @Test
    public void testConfigurationCascadePrecedenceEnvOverUserOverProject() throws Exception {
        Path projectDir = tempDir.resolve("project");
        Path projectConfigDir = projectDir.resolve(MongoConnectionManager.CONFIG_DIRECTORY);
        Files.createDirectories(projectConfigDir);
        Path projectPropsFile = projectConfigDir.resolve(MongoConnectionManager.CONFIG_FILE_NAME);

        Path userPropsFile = tempDir.resolve("fake-home")
                .resolve(MongoConnectionManager.USER_CONFIG_DIRECTORY)
                .resolve(MongoConnectionManager.CONFIG_FILE_NAME);

        String projectUri = "mongodb+srv://projuser:projpass@project.example.mongodb.net/?retryWrites=true";
        String userUri = "mongodb+srv://homeuser:homepass@userprofile.example.mongodb.net/?retryWrites=true";
        String envUri = "mongodb+srv://envuser:envpass@envcluster.example.mongodb.net/?retryWrites=true";

        // 0) Unconfigured when all three cascade tiers are absent
        assertFalse(MongoConnectionManager.isConfigured(projectDir, userPropsFile, null, null));
        try {
            new MongoConnectionManager(projectDir, userPropsFile, null, null);
            fail("Expected PersistenceException when no cascade tier is configured.");
        } catch (PersistenceException ex) {
            assertEquals("ERR-MONGO-CONFIG", ex.getErrorCode());
        }

        // 1) Project-relative config/mongo.properties used when env and user profile are absent
        Files.writeString(projectPropsFile,
                "mongodb.uri=" + projectUri + "\n"
                + "mongodb.database=project_db\n",
                StandardCharsets.UTF_8);
        assertTrue(MongoConnectionManager.isConfigured(projectDir, userPropsFile, null, null));
        try (MongoConnectionManager manager = new MongoConnectionManager(projectDir, userPropsFile, null, null)) {
            assertEquals("project_db", manager.getDatabaseName());
            assertEquals(projectPropsFile.toString(), manager.getConfigSource());
            assertTrue(manager.getMaskedUri().contains("@project.example.mongodb.net"));
            assertFalse(manager.getMaskedUri().contains("projpass"));
        }

        // 2) Portable user profile (~/.legalsync/mongo.properties) overrides project file
        MongoConnectionManager.saveUserProperties(userUri, "user_profile_db", userPropsFile);
        try (MongoConnectionManager manager = new MongoConnectionManager(projectDir, userPropsFile, null, null)) {
            assertEquals("user_profile_db", manager.getDatabaseName());
            assertEquals(userPropsFile.toString(), manager.getConfigSource());
            assertTrue(manager.getMaskedUri().contains("@userprofile.example.mongodb.net"));
            assertFalse(manager.getMaskedUri().contains("homepass"));
        }

        // 3) Environment variable LEGALSYNC_MONGO_URI overrides both user profile and project file
        try (MongoConnectionManager manager = new MongoConnectionManager(projectDir, userPropsFile, envUri, "env_db")) {
            assertEquals("env_db", manager.getDatabaseName());
            assertEquals("env:" + MongoConnectionManager.ENV_MONGO_URI, manager.getConfigSource());
            assertTrue(manager.getMaskedUri().contains("@envcluster.example.mongodb.net"));
            assertFalse(manager.getMaskedUri().contains("envpass"));
        }

        // 4) Placeholder in user profile safely falls back to valid project file
        Files.writeString(userPropsFile,
                "mongodb.uri=mongodb+srv://<usuario>:<password>@<cluster>.mongodb.net/\n"
                + "mongodb.database=ignored_db\n",
                StandardCharsets.UTF_8);
        try (MongoConnectionManager manager = new MongoConnectionManager(projectDir, userPropsFile, "", "")) {
            assertEquals("project_db", manager.getDatabaseName());
            assertEquals(projectPropsFile.toString(), manager.getConfigSource());
        }
    }

    @Test
    public void testSaveUserPropertiesCreatesDirectoryAndRoundTrips() throws Exception {
        Path projectDir = tempDir.resolve("empty-project");
        Files.createDirectories(projectDir);
        Path targetUserProps = tempDir.resolve("isolated-home")
                .resolve(MongoConnectionManager.USER_CONFIG_DIRECTORY)
                .resolve(MongoConnectionManager.CONFIG_FILE_NAME);

        assertFalse(Files.exists(targetUserProps));

        // Reject invalid or placeholder URIs without creating the file
        try {
            MongoConnectionManager.saveUserProperties("invalid-uri", "custom_db", targetUserProps);
            fail("Expected PersistenceException for invalid URI.");
        } catch (PersistenceException ex) {
            assertEquals("ERR-MONGO-CONFIG", ex.getErrorCode());
        }
        assertFalse(Files.exists(targetUserProps));

        try {
            MongoConnectionManager.testConnection("mongodb+srv://<usuario>:<password>@<cluster>.mongodb.net/", "legalsync_db");
            fail("Expected PersistenceException for placeholder URI in testConnection.");
        } catch (PersistenceException ex) {
            assertEquals("ERR-MONGO-CONFIG", ex.getErrorCode());
        }

        // Save valid URI and database, verifying directory creation and UTF-8 round-trip
        String uri = "mongodb+srv://atlasUser:P%40ssw0rd_2026@cluster-demo.example.mongodb.net/?retryWrites=true&w=majority";
        Path savedPath = MongoConnectionManager.saveUserProperties(uri, "legalsync_prod", targetUserProps);
        assertEquals(targetUserProps, savedPath);
        assertTrue(Files.isRegularFile(savedPath));

        try (MongoConnectionManager manager = new MongoConnectionManager(projectDir, targetUserProps, null, null)) {
            assertEquals("legalsync_prod", manager.getDatabaseName());
            assertEquals(targetUserProps.toString(), manager.getConfigSource());
            assertEquals("mongodb+srv://***:***@cluster-demo.example.mongodb.net/?retryWrites=true&w=majority",
                    manager.getMaskedUri());
        }

        // Blank database name defaults cleanly to legalsync_db
        MongoConnectionManager.saveUserProperties(uri, "   ", targetUserProps);
        try (MongoConnectionManager manager = new MongoConnectionManager(projectDir, targetUserProps, null, null)) {
            assertEquals(MongoConnectionManager.DEFAULT_DATABASE, manager.getDatabaseName());
        }
    }

    @Test
    public void testBsonRoundTripPreservesPolymorphicUsersAndFullCaseFile() throws LegalSyncException {
        Gson gson = JsonFileManager.createConfiguredGson();

        User director = JsonFileManager.createDefaultDirector();
        User assistant = new LegalAssistant(5, "Andrés Peña", "asistente@legalsync.ec", "admin123",
                true, "Unidad Judicial Familia Norte");
        User secretary = new Secretary(6, "Sofía Álava", "secretaria@legalsync.ec", "admin123",
                true, "Recepción y Facturación");

        Document dirBson = MongoRepository.toBsonDocument(director, User.class, gson);
        dirBson.put("_id", new ObjectId());
        User dirReloaded = MongoRepository.toEntity(dirBson, User.class, gson);
        assertTrue(dirReloaded instanceof Lawyer);
        assertEquals(Role.DIRECTOR, dirReloaded.getRole());

        Document asstBson = MongoRepository.toBsonDocument(assistant, User.class, gson);
        asstBson.put("_id", new ObjectId());
        User asstReloaded = MongoRepository.toEntity(asstBson, User.class, gson);
        assertTrue(asstReloaded instanceof LegalAssistant);
        assertEquals("Unidad Judicial Familia Norte", ((LegalAssistant) asstReloaded).getJudicialUnit());

        Document secBson = MongoRepository.toBsonDocument(secretary, User.class, gson);
        secBson.put("_id", new ObjectId());
        User secReloaded = MongoRepository.toEntity(secBson, User.class, gson);
        assertTrue(secReloaded instanceof Secretary);
        assertFalse(secReloaded.hasPermission("WRITE"));

        Client client = new Client(1, "1715489632", "María José Peña", "0991234567", "mpena@correo.ec", "Quito");
        Defendant defendant = new Defendant(1, "1708899441", "Jorge Ibáñez", "0994455667", "Quito");
        CaseFile originalCase = new CaseFile(
                101, "17203-2026-00451", "Demanda de alimentos",
                "Sumario", LegalCategory.FAMILY, Priority.HIGH,
                "Unidad Judicial Familia Norte", CaseStatus.ACTIVE,
                LocalDate.of(2026, 10, 10), client, defendant, (Lawyer) director
        );
        originalCase.addExpense(new Expense(1, 101, "Copias certificadas", 5.50, LocalDate.of(2026, 10, 12), false));
        originalCase.addDeadline(new Deadline(1, 101, "Audiencia", "Testigos", DeadlineType.HEARING,
                LocalDate.of(2026, 12, 1), "asistente@legalsync.ec", false));
        originalCase.addDocument(new ec.edu.espe.legalsync.model.Document(1, "Demanda.pdf", "PDF",
                "C:\\casos\\demanda.pdf", LocalDate.of(2026, 10, 10)));
        originalCase.addEvidence(new Evidence(1, "Comprobante", "DOCUMENTAL",
                "C:\\casos\\ev1.pdf", LocalDate.of(2026, 10, 11)));

        Document caseBson = MongoRepository.toBsonDocument(originalCase, CaseFile.class, gson);
        caseBson.put("_id", new ObjectId());
        CaseFile reloadedCase = MongoRepository.toEntity(caseBson, CaseFile.class, gson);

        assertEquals(101, reloadedCase.getCaseId());
        assertEquals(LocalDate.of(2026, 10, 10), reloadedCase.getOpeningDate());
        assertEquals(5.50, reloadedCase.calculateTotalDebt(), 0.001);
        assertEquals(1, reloadedCase.getDeadlines().size());
        assertEquals(1, reloadedCase.getDocuments().size());
        assertEquals(101, reloadedCase.getDocuments().get(0).getCaseId());
        assertEquals(1, reloadedCase.getEvidences().size());
        assertEquals(101, reloadedCase.getEvidences().get(0).getCaseId());

        AuditEntry audit = new AuditEntry(LocalDateTime.of(2026, 11, 21, 23, 30, 0),
                "director@legalsync.ec", Role.DIRECTOR, "TEST_BSON", "17203-2026-00451");
        Document auditBson = MongoRepository.toBsonDocument(audit, AuditEntry.class, gson);
        auditBson.put("_id", new ObjectId());
        AuditEntry reloadedAudit = MongoRepository.toEntity(auditBson, AuditEntry.class, gson);
        assertEquals(audit.getDateTime(), reloadedAudit.getDateTime());
        assertEquals(Role.DIRECTOR, reloadedAudit.getRole());
    }

    @Test
    public void testAllTwelveCollectionNamesDeclared() {
        assertEquals(12, MongoFileManager.ALL_COLLECTION_NAMES.size());
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("users"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("lawyers"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("legal_assistants"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("secretaries"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("clients"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("defendants"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("cases"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("expenses"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("deadlines"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("documents"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("evidences"));
        assertTrue(MongoFileManager.ALL_COLLECTION_NAMES.contains("audit_log"));
    }

    @Test
    public void testLiveAtlasConnectionAndTwelveCollectionsWhenConfigured() throws PersistenceException {
        Path projectDir = Path.of("");
        Assume.assumeTrue("MongoDB Atlas no configurado; omitiendo prueba de integración en vivo.",
                MongoConnectionManager.isConfigured(projectDir));

        try (MongoFileManager mongo = new MongoFileManager(projectDir)) {
            assertTrue(mongo.getConnectionManager().ping());
            mongo.initializeStorage();
            Map<String, Long> counts = mongo.getCollectionDocumentCounts();
            assertEquals(12, counts.size());
            for (String col : MongoFileManager.ALL_COLLECTION_NAMES) {
                assertTrue("La colección '" + col + "' debe tener al menos 1 documento.",
                        counts.getOrDefault(col, 0L) > 0L);
            }

            // Verify all persisted users in Atlas store SHA-256 encrypted passwords
            for (User cloudUser : mongo.loadUsers()) {
                assertTrue("La contraseña de " + cloudUser.getEmail() + " en Atlas debe estar encriptada en SHA-256.",
                        PasswordEncryptor.isEncrypted(cloudUser.getPassword()));
            }

            // Verify live Client create + native deleteOne on MongoDB Atlas clients collection
            long initialClientsCount = counts.get(MongoFileManager.COLLECTION_CLIENTS);
            java.util.List<Client> currentClients = new java.util.ArrayList<>(mongo.loadClients());
            Client tempClient = new Client(99999, "1799999999", "Cliente Temporal Prueba CRUD",
                    "0990009999", "temp.crud@correo.ec", "Quito");
            currentClients.add(tempClient);
            mongo.saveClients(currentClients);
            assertEquals(initialClientsCount + 1, mongo.getClientRepository().loadAll().size());

            assertTrue(mongo.deleteClient(99999));
            assertEquals(initialClientsCount, mongo.getClientRepository().loadAll().size());
        }
    }
}
