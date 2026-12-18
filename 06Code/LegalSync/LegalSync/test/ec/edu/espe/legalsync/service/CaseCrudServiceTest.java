package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.EntityNotFoundException;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.UnauthorizedActionException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseFileData;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Document;
import ec.edu.espe.legalsync.model.Evidence;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.Role;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests verifying the complete CRUD lifecycle for cases, expenses,
 * deadlines, documents, and evidences using {@link CaseFileData}, including
 * RBAC enforcement for read-only {@link Role#SECRETARY}.
 *
 * @author CodeLex Team, ESPE
 */
public class CaseCrudServiceTest {

    private Path tempDir;
    private LegalSyncService appService;
    private Client client;
    private Lawyer lawyer;

    @Before
    public void setUp() throws IOException, LegalSyncException {
        tempDir = Files.createTempDirectory("legalsync-case-crud-test-");
        appService = new LegalSyncService(tempDir);
        appService.authenticate("director@legalsync.ec", "admin123");
        client = appService.registerClient("1710020030", "Elena Torres", "0991112222",
                "etorres@correo.ec", "Av. Amazonas, Quito");
        lawyer = appService.getAuthenticationService().getLawyers().get(0);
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
    public void testCaseFileDataCreateUpdateAndDeleteCase() throws LegalSyncException {
        Defendant def = new Defendant(1, "1709988776", "Carlos Vera", "0980001111", "Quito");
        CaseFileData createData = new CaseFileData(
                "17203-2026-00900", "Juicio Ejecutivo Inicial", "Procedimiento Ejecutivo",
                LegalCategory.CIVIL, Priority.MEDIUM, CaseStatus.ACTIVE,
                "Unidad Judicial Civil Quito", LocalDate.of(2026, 11, 1),
                client, List.of(lawyer), def);

        CaseFile created = appService.registerCaseFile(200, createData);
        assertEquals(200, created.getCaseId());
        assertEquals("Juicio Ejecutivo Inicial", created.getTitle());

        CaseFileData updateData = new CaseFileData(
                "17203-2026-00900", "Juicio Ejecutivo Actualizado", "Procedimiento Sumario",
                LegalCategory.CIVIL, Priority.HIGH, CaseStatus.PASSIVE,
                "Unidad Judicial Civil Norte", LocalDate.of(2026, 11, 2),
                client, List.of(lawyer), def);
        CaseFile updated = appService.updateCase(200, updateData);
        assertEquals("Juicio Ejecutivo Actualizado", updated.getTitle());
        assertEquals(CaseStatus.PASSIVE, updated.getStatus());

        assertTrue(appService.deleteCase(200));
        assertNull(appService.findCaseById(200));

        LegalSyncService reloaded = new LegalSyncService(tempDir);
        assertNull(reloaded.findCaseById(200));
    }

    @Test
    public void testExpenseDeadlineDocumentAndEvidenceUpdateDelete() throws LegalSyncException {
        Defendant def = new Defendant(1, "1709988776", "Carlos Vera", "0980001111", "Quito");
        CaseFileData data = new CaseFileData(
                "17203-2026-00901", "Caso Integral CRUD", "Procedimiento Sumario",
                LegalCategory.FAMILY, Priority.HIGH, CaseStatus.ACTIVE,
                "Unidad Judicial Familia Norte", LocalDate.of(2026, 11, 10),
                client, List.of(lawyer), def);
        appService.registerCaseFile(201, data);

        Expense exp = appService.addExpenseToCase(201, "Copias simples", 10.00, "2026-11-11", false);
        Expense updExp = appService.updateExpense(201, exp.getExpenseId(),
                "Copias certificadas", 25.50, LocalDate.of(2026, 11, 12), true);
        assertEquals("Copias certificadas", updExp.getDescription());
        assertEquals(25.50, updExp.getAmount(), 0.001);
        assertTrue(updExp.isPaid());
        assertTrue(appService.deleteExpense(201, exp.getExpenseId()));
        assertTrue(appService.findCaseById(201).getExpenses().isEmpty());

        Deadline dl = appService.addDeadlineToCase(201, "Audiencia preliminar",
                "Presentar pruebas", "HEARING", "2026-12-20", lawyer.getEmail());
        assertTrue(appService.deleteDeadline(201, dl.getDeadlineId()));
        assertTrue(appService.findCaseById(201).getDeadlines().isEmpty());

        Document doc = appService.attachDocumentToCase(201, "Demanda.pdf", "PDF",
                "C:\\casos\\demanda.pdf", "2026-11-10");
        assertTrue(appService.deleteDocument(201, doc.getDocumentId()));
        assertTrue(appService.findCaseById(201).getDocuments().isEmpty());

        Evidence ev = appService.attachEvidenceToCase(201, "Comprobante", "DOCUMENTAL",
                "C:\\casos\\comp.pdf", "2026-11-10");
        assertTrue(appService.deleteEvidence(201, ev.getEvidenceId()));
        assertTrue(appService.findCaseById(201).getEvidences().isEmpty());
    }

    @Test
    public void testSecretaryIsBlockedFromDeleteAndExpenseUpdateOperations() throws LegalSyncException {
        Defendant def = new Defendant(1, "1709988776", "Carlos Vera", "0980001111", "Quito");
        CaseFileData data = new CaseFileData(
                "17203-2026-00902", "Caso Protegido RBAC", "Procedimiento Sumario",
                LegalCategory.LABOR, Priority.LOW, CaseStatus.ACTIVE,
                "Unidad Judicial Trabajo Quito", LocalDate.of(2026, 11, 10),
                client, List.of(lawyer), def);
        appService.registerCaseFile(202, data);
        Expense exp = appService.addExpenseToCase(202, "Tasa", 15.0, "2026-11-11", false);
        Deadline dl = appService.addDeadlineToCase(202, "Escrito", "Entregar", "FILING",
                "2026-12-22", lawyer.getEmail());
        Document doc = appService.attachDocumentToCase(202, "Anexo.pdf", "PDF",
                "C:\\casos\\anexo.pdf", "2026-11-11");
        Evidence ev = appService.attachEvidenceToCase(202, "Foto", "FOTOGRAFÍA",
                "C:\\casos\\foto.png", "2026-11-11");

        appService.authenticate("secretaria@legalsync.ec", "admin123");

        assertThrows(UnauthorizedActionException.class, () -> appService.deleteCase(202));
        assertThrows(UnauthorizedActionException.class, () -> appService.updateExpense(
                202, exp.getExpenseId(), "Editado", 50.0, LocalDate.now(), true));
        assertThrows(UnauthorizedActionException.class, () -> appService.deleteExpense(202, exp.getExpenseId()));
        assertThrows(UnauthorizedActionException.class, () -> appService.deleteDeadline(202, dl.getDeadlineId()));
        assertThrows(UnauthorizedActionException.class, () -> appService.deleteDocument(202, doc.getDocumentId()));
        assertThrows(UnauthorizedActionException.class, () -> appService.deleteEvidence(202, ev.getEvidenceId()));
    }

    @Test(expected = EntityNotFoundException.class)
    public void testDeleteNonExistentCaseThrowsEntityNotFoundException() throws LegalSyncException {
        appService.deleteCase(99999);
    }

    @Test
    public void testChildEntityIdsAreGloballyUniqueAcrossCasesAndCarryCaseId() throws LegalSyncException {
        Defendant def1 = new Defendant(1, "1709988776", "Carlos Vera", "0980001111", "Quito");
        Defendant def2 = new Defendant(2, "1708877665", "Ana Morales", "0980002222", "Quito");
        appService.registerCaseFile(301, new CaseFileData(
                "17203-2026-00910", "Caso Uno", "Sumario",
                LegalCategory.CIVIL, Priority.MEDIUM, CaseStatus.ACTIVE,
                "Unidad Civil", LocalDate.of(2026, 11, 1), client, List.of(lawyer), def1));
        appService.registerCaseFile(302, new CaseFileData(
                "17203-2026-00911", "Caso Dos", "Sumario",
                LegalCategory.LABOR, Priority.HIGH, CaseStatus.ACTIVE,
                "Unidad Laboral", LocalDate.of(2026, 11, 2), client, List.of(lawyer), def2));

        Expense exp1 = appService.addExpenseToCase(301, "Gasto 1", 10.0, "2026-11-10", false);
        Expense exp2 = appService.addExpenseToCase(302, "Gasto 2", 20.0, "2026-11-11", false);
        assertNotEquals(exp1.getExpenseId(), exp2.getExpenseId());

        Deadline dl1 = appService.addDeadlineToCase(301, "Audiencia 1", "Disp 1", "HEARING",
                "2026-12-20", lawyer.getEmail());
        Deadline dl2 = appService.addDeadlineToCase(302, "Audiencia 2", "Disp 2", "HEARING",
                "2026-12-21", lawyer.getEmail());
        assertNotEquals(dl1.getDeadlineId(), dl2.getDeadlineId());

        Document doc1 = appService.attachDocumentToCase(301, "Doc1.pdf", "PDF",
                "C:\\casos\\doc1.pdf", "2026-11-10");
        Document doc2 = appService.attachDocumentToCase(302, "Doc2.pdf", "PDF",
                "C:\\casos\\doc2.pdf", "2026-11-11");
        assertNotEquals(doc1.getDocumentId(), doc2.getDocumentId());
        assertEquals(301, doc1.getCaseId());
        assertEquals(302, doc2.getCaseId());

        Evidence ev1 = appService.attachEvidenceToCase(301, "Evidencia 1", "DOCUMENTAL",
                "C:\\casos\\ev1.pdf", "2026-11-10");
        Evidence ev2 = appService.attachEvidenceToCase(302, "Evidencia 2", "DOCUMENTAL",
                "C:\\casos\\ev2.pdf", "2026-11-11");
        assertNotEquals(ev1.getEvidenceId(), ev2.getEvidenceId());
        assertEquals(301, ev1.getCaseId());
        assertEquals(302, ev2.getCaseId());
    }
}
