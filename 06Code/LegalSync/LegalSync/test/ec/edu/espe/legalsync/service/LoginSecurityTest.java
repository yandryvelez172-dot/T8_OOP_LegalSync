package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.AuthenticationException;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.utils.JsonFileManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests verifying anti-brute-force login lockout (5 failures -> 30s lock
 * + {@code LOGIN_LOCKOUT} audit entry), live user refresh from storage, and
 * rejection of NoSQL/XSS login payloads.
 *
 * @author CodeLex Team, ESPE
 */
public class LoginSecurityTest {

    private Path tempDir;
    private LegalSyncService appService;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("legalsync-login-sec-test-");
        appService = new LegalSyncService(tempDir);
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
    public void testFiveFailedAttemptsTriggerThirtySecondLockoutAndAuditEvent() throws LegalSyncException {
        AuthenticationService auth = appService.getAuthenticationService();
        AtomicLong fakeNow = new AtomicLong(1_700_000_000_000L);
        auth.setClockMillis(fakeNow::get);

        for (int attempt = 1; attempt <= 4; attempt++) {
            try {
                auth.login("director@legalsync.ec", "wrong-pass-" + attempt);
                fail("Invalid credentials must fail on attempt " + attempt);
            } catch (AuthenticationException expected) {
                assertEquals("ERR-INVALID-CREDENTIALS", expected.getErrorCode());
                assertFalse(auth.isLoginLocked());
            }
        }

        // 5th consecutive failed attempt locks login for 30s
        try {
            auth.login("director@legalsync.ec", "wrong-pass-5");
            fail("5th failed attempt must trigger 30s lockout.");
        } catch (AuthenticationException lockedEx) {
            assertEquals("ERR-LOGIN-LOCKED", lockedEx.getErrorCode());
            assertTrue(auth.isLoginLocked());
            assertEquals(30L, auth.getRemainingLockoutSeconds());
        }

        // Even valid credentials must be rejected while inside the 30s lockout window
        fakeNow.addAndGet(15_000L);
        try {
            auth.login("director@legalsync.ec", "admin123");
            fail("Valid login must still be blocked during 30s lockout.");
        } catch (AuthenticationException stillLocked) {
            assertEquals("ERR-LOGIN-LOCKED", stillLocked.getErrorCode());
            assertEquals(15L, auth.getRemainingLockoutSeconds());
        }

        // After 30 seconds elapse, valid login succeeds and audit log contains LOGIN_LOCKOUT
        fakeNow.addAndGet(16_000L);
        assertFalse(auth.isLoginLocked());
        User director = auth.login("director@legalsync.ec", "admin123");
        assertNotNull(director);

        List<AuditEntry> audits = appService.getAuditLog();
        boolean hasLockoutEvent = audits.stream()
                .anyMatch(a -> a.getAction() != null && a.getAction().contains("LOGIN_LOCKOUT"));
        assertTrue("audit_log debe registrar el evento LOGIN_LOCKOUT.", hasLockoutEvent);
    }

    @Test
    public void testLiveStorageRefreshDetectsExternalAccountDisablingWithoutRestart() throws LegalSyncException {
        // Simulate an external change made directly in Compass / JSON storage while app is running
        JsonFileManager externalWriter = new JsonFileManager(tempDir);
        List<User> externalUsers = externalWriter.loadUsers();
        externalUsers.stream()
                .filter(u -> "socia@legalsync.ec".equalsIgnoreCase(u.getEmail()))
                .findFirst()
                .ifPresent(u -> u.setActive(false));
        externalWriter.saveUsers(externalUsers);

        try {
            appService.authenticate("socia@legalsync.ec", "admin123");
            fail("Externally disabled account must be blocked immediately on live login check.");
        } catch (AuthenticationException expected) {
            assertEquals("ERR-ACCOUNT-DISABLED", expected.getErrorCode());
        }
    }

    @Test
    public void testRejectsInjectionInLoginEmail() throws LegalSyncException {
        try {
            appService.authenticate("{\"$ne\": null}", "admin123");
            fail("NoSQL operator payload in login email must be rejected.");
        } catch (ValidationException expected) {
            assertEquals("ERR-UNSAFE-INPUT", expected.getErrorCode());
        }
    }

    @Test
    public void testUnregisteredEmailReturnsSameGenericErrorAsWrongPassword() throws LegalSyncException {
        AuthenticationException unknownEmailEx = null;
        try {
            appService.authenticate("noexiste@legalsync.ec", "cualquierClave");
            fail("Unregistered email must fail authentication.");
        } catch (AuthenticationException ex) {
            unknownEmailEx = ex;
        }

        AuthenticationException wrongPasswordEx = null;
        try {
            appService.authenticate("director@legalsync.ec", "claveIncorrecta");
            fail("Wrong password must fail authentication.");
        } catch (AuthenticationException ex) {
            wrongPasswordEx = ex;
        }

        assertNotNull(unknownEmailEx);
        assertNotNull(wrongPasswordEx);
        assertEquals("ERR-INVALID-CREDENTIALS", unknownEmailEx.getErrorCode());
        assertEquals(wrongPasswordEx.getErrorCode(), unknownEmailEx.getErrorCode());
        assertEquals(wrongPasswordEx.getMessage(), unknownEmailEx.getMessage());
    }
}
