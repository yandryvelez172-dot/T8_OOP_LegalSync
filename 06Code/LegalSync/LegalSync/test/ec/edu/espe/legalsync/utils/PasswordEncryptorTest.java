package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.AuthenticationException;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests verifying SHA-256 password encryption, credential matching,
 * idempotence, and automatic migration of legacy plain-text passwords.
 *
 * @author CodeLex Team, ESPE
 */
public class PasswordEncryptorTest {

    private static final String ADMIN123_SHA256 =
            "240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9";

    private Path tempDir;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("legalsync-pwd-test-");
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
    public void testSha256EncryptAndIsEncryptedDetection() {
        String encrypted = PasswordEncryptor.encrypt("admin123");
        assertEquals(64, encrypted.length());
        assertEquals(ADMIN123_SHA256, encrypted);
        assertTrue(PasswordEncryptor.isEncrypted(encrypted));
        assertTrue(PasswordEncryptor.isEncrypted(encrypted.toUpperCase(Locale.ROOT)));

        assertFalse(PasswordEncryptor.isEncrypted("admin123"));
        assertFalse(PasswordEncryptor.isEncrypted(""));
        assertFalse(PasswordEncryptor.isEncrypted(null));
        assertFalse(PasswordEncryptor.isEncrypted("g".repeat(64)));
    }

    @Test
    public void testMatchesValidatesCorrectAndIncorrectCredentials() {
        String storedHash = PasswordEncryptor.encrypt("ClaveSegura#2026");

        assertTrue(PasswordEncryptor.matches("ClaveSegura#2026", storedHash));
        assertFalse(PasswordEncryptor.matches("claveSegura#2026", storedHash));
        assertFalse(PasswordEncryptor.matches("otraClave", storedHash));
        assertFalse(PasswordEncryptor.matches(storedHash, storedHash));
        assertFalse(PasswordEncryptor.matches(null, storedHash));
        assertFalse(PasswordEncryptor.matches("ClaveSegura#2026", null));
        assertFalse(PasswordEncryptor.matches("ClaveSegura#2026", ""));
    }

    @Test
    public void testEncryptIdempotencePreventsDoubleHashing() {
        String firstHash = PasswordEncryptor.encrypt("admin123");
        String secondHash = PasswordEncryptor.encrypt(firstHash);
        String upperNormalized = PasswordEncryptor.encrypt(firstHash.toUpperCase(Locale.ROOT));

        assertEquals(firstHash, secondHash);
        assertEquals(firstHash, upperNormalized);
        assertTrue(PasswordEncryptor.matches("admin123", secondHash));
    }

    @Test
    public void testAutomaticMigrationOfLegacyPlaintextPasswordsAndPasswordChange()
            throws IOException, LegalSyncException {
        Path dataDir = tempDir.resolve("data");
        Files.createDirectories(dataDir);
        String legacyPlainUsersJson = """
                [
                  {
                    "userId": 1,
                    "name": "Director Principal",
                    "email": "director@legalsync.ec",
                    "password": "admin123",
                    "role": "DIRECTOR",
                    "active": true,
                    "specialty": "Director Principal",
                    "licenseNumber": "MAT-17-2026-001"
                  }
                ]
                """;
        Path usersFile = dataDir.resolve("users.json");
        Files.writeString(usersFile, legacyPlainUsersJson, StandardCharsets.UTF_8);

        LegalSyncService service = new LegalSyncService(tempDir);
        List<User> loadedUsers = service.getUsers();
        assertEquals(1, loadedUsers.size());
        assertEquals(ADMIN123_SHA256, loadedUsers.get(0).getPassword());
        assertTrue(PasswordEncryptor.isEncrypted(loadedUsers.get(0).getPassword()));

        String persistedJson = Files.readString(usersFile, StandardCharsets.UTF_8);
        assertFalse(persistedJson.contains("\"admin123\""));
        assertTrue(persistedJson.contains(ADMIN123_SHA256));

        User loggedIn = service.authenticate("director@legalsync.ec", "admin123");
        assertNotNull(loggedIn);

        service.changeCurrentUserPassword("admin123", "NuevaClave2026");
        assertTrue(PasswordEncryptor.isEncrypted(loggedIn.getPassword()));
        assertTrue(PasswordEncryptor.matches("NuevaClave2026", loggedIn.getPassword()));

        service.logout();
        try {
            service.authenticate("director@legalsync.ec", "admin123");
            fail("Old password must no longer authenticate after password change.");
        } catch (AuthenticationException expected) {
            assertEquals("ERR-INVALID-CREDENTIALS", expected.getErrorCode());
        }
        assertNotNull(service.authenticate("director@legalsync.ec", "NuevaClave2026"));
    }
}
