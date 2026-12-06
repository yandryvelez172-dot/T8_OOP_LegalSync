package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.EntityNotFoundException;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.UnauthorizedActionException;
import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.utils.JsonFileManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests verifying the complete CRUD lifecycle (Create, Read All / Search,
 * Update, Delete) for {@link Client}, including RBAC restrictions, referential
 * integrity against linked cases, and audit trail logging.
 *
 * @author CodeLex Team, ESPE
 */
public class ClientCrudServiceTest {

    private Path tempDir;
    private LegalSyncService appService;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("legalsync-client-crud-test-");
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
    public void testCompleteClientCrudCreateSearchUpdateDeleteAndPersistence() throws LegalSyncException {
        User director = appService.authenticate("director@legalsync.ec", "admin123");

        // Create
        Client c1 = appService.registerClient("1710020030", "Elena Torres", "0991112222",
                "etorres@correo.ec", "Av. Amazonas, Quito");
        Client c2 = appService.registerClient("1798877665001", "Constructora Andina S.A.", "0983334444",
                "contacto@andina.ec", "Cumbayá, Quito");
        assertEquals(2, appService.getClients().size());

        // Read All / Search by ID, Cédula/RUC, and Name
        assertEquals(2, appService.searchClients("").size());
        assertEquals(1, appService.searchClients(String.valueOf(c1.getClientId())).size());
        assertEquals(1, appService.searchClients("1798877665001").size());
        assertEquals(1, appService.searchClients("Andina").size());

        // Update
        Client updated = appService.updateClient(c1.getClientId(), "Elena Torres Vega",
                "0995556666", "elena.vega@correo.ec", "Sector La Carolina, Quito");
        assertEquals("Elena Torres Vega", updated.getName());
        assertEquals("0995556666", updated.getPhone());

        // Delete
        assertTrue(appService.deleteClient(director, c1.getClientId()));
        assertNull(appService.findClientById(c1.getClientId()));
        assertEquals(1, appService.getClients().size());

        // Verify persisted deletion on disk
        JsonFileManager freshReader = new JsonFileManager(tempDir);
        List<Client> diskClients = freshReader.loadClients();
        assertEquals(1, diskClients.size());
        assertEquals(c2.getClientId(), diskClients.get(0).getClientId());

        // Verify DELETE_CLIENT recorded in audit_log
        List<AuditEntry> audits = appService.getAuditLog();
        boolean hasDeleteAudit = audits.stream()
                .anyMatch(a -> a.getAction() != null && a.getAction().startsWith("DELETE_CLIENT"));
        assertTrue(hasDeleteAudit);
    }

    @Test
    public void testDeleteClientWithLinkedCaseThrowsValidationException() throws LegalSyncException {
        User director = appService.authenticate("director@legalsync.ec", "admin123");
        Client linkedClient = appService.registerClient("1723456789", "Roberto Salazar",
                "0997778888", "rsalazar@correo.ec", "Quito");
        Defendant defendant = new Defendant(1, "1701122334", "Demandado Prueba", "0990001111", "Quito");

        appService.registerCaseFile(
                501, "17203-2026-09999", "Juicio Civil de Cobro", "Ordinario",
                "CIVIL", "HIGH", "Unidad Judicial Civil Quito", "ACTIVE",
                "2026-11-15", linkedClient, defendant, (Lawyer) director
        );

        try {
            appService.deleteClient(director, linkedClient.getClientId());
            fail("Deleting a client with linked cases must throw ValidationException.");
        } catch (ValidationException expected) {
            assertEquals("ERR-CLIENT-HAS-CASES", expected.getErrorCode());
        }
        assertNotNull(appService.findClientById(linkedClient.getClientId()));
    }

    @Test
    public void testSecretaryCannotDeleteClient() throws LegalSyncException {
        appService.authenticate("director@legalsync.ec", "admin123");
        Client client = appService.registerClient("1755667788", "Lucía Paredes",
                "0981231234", "lparedes@correo.ec", "Quito");
        appService.logout();

        User secretary = appService.authenticate("secretaria@legalsync.ec", "admin123");
        try {
            appService.deleteClient(secretary, client.getClientId());
            fail("SECRETARY must be blocked from deleting clients.");
        } catch (UnauthorizedActionException expected) {
            assertEquals("ERR-ROLE-READONLY", expected.getErrorCode());
        }
        assertNotNull(appService.findClientById(client.getClientId()));
    }

    @Test(expected = EntityNotFoundException.class)
    public void testDeleteNonExistentClientThrowsEntityNotFound() throws LegalSyncException {
        User director = appService.authenticate("director@legalsync.ec", "admin123");
        appService.deleteClient(director, 8888);
    }
}
