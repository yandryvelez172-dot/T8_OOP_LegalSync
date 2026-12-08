package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.AuthenticationException;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.UnauthorizedActionException;
import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.User;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests verifying Role-Based Access Control (RBAC): DIRECTOR exclusive
 * privileges (BR-001) vs. SECRETARY strict read-only restrictions (BR-002,
 * R-002, SRS Section 11).
 *
 * @author CodeLex Team, ESPE
 */
public class RolePermissionServiceTest {

    private Path tempDir;
    private LegalSyncService appService;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("legalsync-rbac-test-");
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
                        // Best-effort cleanup of temp directory
                    }
                });
            }
        }
    }

    @Test
    public void testDirectorHasFullAccessAndCanManageUsersAndAudit() throws LegalSyncException {
        User director = appService.authenticate("director@legalsync.ec", "admin123");

        assertEquals(Role.DIRECTOR, director.getRole());
        assertTrue(director.hasPermission(Permissible.PERMISSION_MANAGE_USERS));
        assertTrue(director.hasPermission(Permissible.PERMISSION_WRITE));
        assertTrue(director.hasPermission(Permissible.PERMISSION_VIEW_AUDIT));

        User created = appService.getAuthenticationService().registerOrUpdateUser(
                "Abg. Prueba", "prueba@legalsync.ec", "pass123", Role.JUNIOR_LAWYER, true, "MAT-01");
        assertEquals(Role.JUNIOR_LAWYER, created.getRole());

        Client client = appService.registerClient("1711122233", "Cliente Demo", "0990001111",
                "demo@correo.ec", "Quito");
        assertNotNull(client);
        assertTrue(appService.getAuditLog().size() >= 3);
    }

    @Test
    public void testSecretaryIsStrictlyReadOnlyAndBlockedFromWritesAndAudit() throws LegalSyncException {
        User secretary = appService.authenticate("secretaria@legalsync.ec", "admin123");

        assertEquals(Role.SECRETARY, secretary.getRole());
        assertTrue(secretary.hasPermission(Permissible.PERMISSION_READ));
        assertTrue(secretary.hasPermission(Permissible.PERMISSION_EXPORT_REPORTS));
        assertFalse(secretary.hasPermission(Permissible.PERMISSION_WRITE));
        assertFalse(secretary.hasPermission(Permissible.PERMISSION_MANAGE_USERS));
        assertFalse(secretary.hasPermission(Permissible.PERMISSION_VIEW_AUDIT));

        try {
            appService.registerClient("1700001111", "No Permitido", "0990000000", "no@correo.ec", "Quito");
            fail("SECRETARY should be blocked from registering clients.");
        } catch (UnauthorizedActionException expected) {
            assertEquals("ERR-ROLE-READONLY", expected.getErrorCode());
        }

        try {
            appService.getAuditLog();
            fail("SECRETARY should be blocked from viewing audit logs.");
        } catch (UnauthorizedActionException expected) {
            assertEquals("ERR-AUDIT-DENIED", expected.getErrorCode());
        }

        assertTrue(appService.exportAllReportsToCsv());
    }

    @Test(expected = UnauthorizedActionException.class)
    public void testPartnerCannotManageUserRoles() throws LegalSyncException {
        appService.authenticate("socia@legalsync.ec", "admin123");
        appService.getAuthenticationService().assignUserRole("junior@legalsync.ec", Role.DIRECTOR);
    }

    @Test(expected = AuthenticationException.class)
    public void testDisabledUserAccountIsRejectedAtLogin() throws LegalSyncException {
        appService.authenticate("director@legalsync.ec", "admin123");
        appService.getAuthenticationService().setUserActiveStatus("junior@legalsync.ec", false);
        appService.logout();

        appService.authenticate("junior@legalsync.ec", "admin123");
    }

    @Test
    public void testUpdateCasePersistsAllFieldsAndEnforcesWriteRbac() throws LegalSyncException {
        appService.authenticate("director@legalsync.ec", "admin123");
        Client client1 = appService.registerClient("1711122233", "Cliente Uno",
                "0990001111", "uno@correo.ec", "Quito Norte");
        Client client2 = appService.registerClient("1722233344", "Cliente Dos",
                "0980002222", "dos@correo.ec", "Quito Sur");
        Lawyer lawyer = appService.getAuthenticationService().getLawyers().get(0);
        Defendant def = appService.getClientService().createValidatedDefendant(
                301, "1733344455", "Demandado Inicial", "0991112222", "Centro");

        CaseFile created = appService.getCaseService().registerCaseFile(
                301, "17203-2026-00301", "Caso Original", "Sumario",
                LegalCategory.CIVIL, Priority.LOW, "Unidad Civil A",
                CaseStatus.ACTIVE, LocalDate.of(2026, 10, 1), client1, def, lawyer);

        CaseFile updated = appService.getCaseService().updateCase(
                created.getCaseId(),
                "17203-2026-00301-MOD",
                "Caso Actualizado Integral",
                "Ordinario",
                LegalCategory.LABOR,
                Priority.HIGH,
                CaseStatus.PASSIVE,
                "Unidad Laboral Quito",
                LocalDate.of(2026, 10, 20),
                client2,
                lawyer,
                "1744455566",
                "Demandado Actualizado",
                "0987654321",
                "Valle de los Chillos"
        );

        assertEquals("17203-2026-00301-MOD", updated.getDocketNumber());
        assertEquals("Caso Actualizado Integral", updated.getTitle());
        assertEquals("Ordinario", updated.getProcessClass());
        assertEquals(LegalCategory.LABOR, updated.getCategory());
        assertEquals(Priority.HIGH, updated.getPriority());
        assertEquals(CaseStatus.PASSIVE, updated.getStatus());
        assertEquals("Unidad Laboral Quito", updated.getJudicialUnit());
        assertEquals(LocalDate.of(2026, 10, 20), updated.getOpeningDate());
        assertEquals(client2.getClientId(), updated.getClient().getClientId());
        assertEquals("1744455566", updated.getDefendant().getIdNumber());
        assertEquals("Demandado Actualizado", updated.getDefendant().getName());
        assertTrue(appService.getAuditLog().stream().anyMatch(a ->
                a.getAction() != null && a.getAction().startsWith("UPDATE_CASE")));

        appService.logout();
        appService.authenticate("secretaria@legalsync.ec", "admin123");
        try {
            appService.getCaseService().updateCase(
                    created.getCaseId(),
                    "17203-2026-00301-SEC",
                    "Intento Secretaria",
                    "Sumario",
                    LegalCategory.CIVIL,
                    Priority.LOW,
                    CaseStatus.ACTIVE,
                    "Unidad Civil",
                    LocalDate.of(2026, 10, 21),
                    client2,
                    lawyer,
                    "1744455566",
                    "Demandado",
                    "0999999999",
                    "Quito"
            );
            fail("SECRETARY should be blocked from updating cases.");
        } catch (UnauthorizedActionException expected) {
            assertEquals("ERR-ROLE-READONLY", expected.getErrorCode());
        }
    }

    @Test
    public void testRegisterAndUpdateCaseWithMultipleLawyersAndValidation() throws LegalSyncException {
        appService.authenticate("director@legalsync.ec", "admin123");
        Client client = appService.registerClient("1711122233", "Cliente Multiabogado",
                "0990001111", "multi@correo.ec", "Quito Norte");
        List<Lawyer> availableLawyers = appService.getAuthenticationService().getLawyers();
        assertTrue(availableLawyers.size() >= 3);

        Lawyer director = availableLawyers.get(0);
        Lawyer partner = availableLawyers.get(1);
        Lawyer associate = availableLawyers.get(2);
        Defendant def = appService.getClientService().createValidatedDefendant(
                401, "1733344455", "Demandado Multi", "0991112222", "Centro");

        CaseFile created = appService.getCaseService().registerCaseFile(
                401, "17203-2026-00401", "Caso Equipo Legal", "Ordinario",
                LegalCategory.CIVIL, Priority.HIGH, "Unidad Civil Quito",
                CaseStatus.ACTIVE, LocalDate.of(2026, 11, 1),
                client, def, Arrays.asList(director, partner, director));

        assertEquals(2, created.getAssignedLawyers().size());
        assertEquals(director.getEmail(), created.getAssignedLawyer().getEmail());

        LegalSyncService reloadedService = new LegalSyncService(tempDir);
        CaseFile reloaded = reloadedService.findCaseById(401);
        assertNotNull(reloaded);
        assertEquals(2, reloaded.getAssignedLawyers().size());
        assertTrue(reloaded.getAssignedLawyersDisplay().contains(partner.getName()));

        CaseFile updated = appService.updateCase(
                401,
                "17203-2026-00401",
                "Caso Equipo Legal Actualizado",
                "Sumario",
                LegalCategory.FAMILY,
                Priority.HIGH,
                CaseStatus.ACTIVE,
                "Unidad Familia Quito",
                LocalDate.of(2026, 11, 2),
                client,
                Arrays.asList(partner, associate, associate),
                "1733344455",
                "Demandado Multi",
                "0991112222",
                "Centro"
        );
        assertEquals(2, updated.getAssignedLawyers().size());
        assertEquals(partner.getEmail(), updated.getAssignedLawyer().getEmail());
        assertEquals(partner.getName() + ", " + associate.getName(), updated.getAssignedLawyersDisplay());

        try {
            appService.getCaseService().registerCaseFile(
                    402, "17203-2026-00402", "Sin Abogados", "Ordinario",
                    LegalCategory.CIVIL, Priority.LOW, "Unidad Civil",
                    CaseStatus.ACTIVE, LocalDate.of(2026, 11, 3),
                    client, def, Collections.emptyList());
            fail("Expected ValidationException when assignedLawyers is empty.");
        } catch (ValidationException expected) {
            assertEquals("ERR-CASE-LAWYER", expected.getErrorCode());
        }

        Lawyer inactiveLawyer = new Lawyer(99, "Abg. Inactivo", "inactivo@legalsync.ec",
                "admin123", Role.JUNIOR_LAWYER, false, "Abogado Junior", "MAT-99");
        try {
            appService.getCaseService().updateCase(
                    401, "17203-2026-00401", "Caso Equipo Legal", "Sumario",
                    LegalCategory.FAMILY, Priority.HIGH, CaseStatus.ACTIVE,
                    "Unidad Familia Quito", LocalDate.of(2026, 11, 2),
                    client, Arrays.asList(partner, inactiveLawyer),
                    "1733344455", "Demandado Multi", "0991112222", "Centro");
            fail("Expected ValidationException when an assigned lawyer is inactive.");
        } catch (ValidationException expected) {
            assertEquals("ERR-CASE-LAWYER-INACTIVE", expected.getErrorCode());
        }
    }
}
