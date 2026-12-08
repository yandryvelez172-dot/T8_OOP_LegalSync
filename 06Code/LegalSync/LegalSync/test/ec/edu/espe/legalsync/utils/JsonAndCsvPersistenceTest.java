package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Evidence;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalAssistant;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.Secretary;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
 * Unit tests validating Gson UTF-8 JSON persistence, SRS R-003 corruption
 * recovery, polymorphic User deserialization, and RFC 4180 CSV report export
 * and import (SRS Section 11.2).
 *
 * @author CodeLex Team, ESPE
 */
public class JsonAndCsvPersistenceTest {

    private Path tempDir;
    private JsonFileManager jsonManager;
    private CsvReportGenerator csvGenerator;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("legalsync-persistence-test-");
        jsonManager = new JsonFileManager(tempDir);
        csvGenerator = new CsvReportGenerator(jsonManager.getReportsDirectory());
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
    public void testAutoRecoveryHealsCorruptedJsonFilesAndCreatesDefaultUsers() throws Exception {
        Path dataDir = tempDir.resolve("data");
        Files.createDirectories(dataDir);
        Files.writeString(dataDir.resolve("users.json"), "[", StandardCharsets.UTF_8);
        Files.writeString(dataDir.resolve("cases.json"), "{broken", StandardCharsets.UTF_8);

        jsonManager.initializeStorage();
        List<User> users = jsonManager.loadUsers();
        List<CaseFile> cases = jsonManager.loadCases();

        assertEquals(6, users.size());
        assertTrue(users.get(0) instanceof Lawyer);
        assertTrue(users.get(4) instanceof LegalAssistant);
        assertTrue(users.get(5) instanceof Secretary);
        assertTrue(cases.isEmpty());
    }

    @Test
    public void testFullCaseFileJsonAndCsvRoundTripPreservesUtf8AndEscaping() throws LegalSyncException {
        jsonManager.initializeStorage();
        Lawyer director = JsonFileManager.createDefaultDirector();
        Client client = new Client(1, "1790012345001", "Comercializadora \"El Niño\", S.A.",
                "0987654321", "legal@elnino.ec", "Calle España, Quito");
        Defendant defendant = new Defendant(1, "1708899441", "Jorge Ibáñez", "0994455667", "Quito");

        CaseFile caseFile = new CaseFile(
                101, "17203-2026-00451", "Demanda de alimentos — Peña",
                "Sumario", LegalCategory.FAMILY, Priority.HIGH,
                "Unidad Judicial de Familia, Niñez y Adolescencia",
                CaseStatus.ACTIVE, LocalDate.of(2026, 10, 10),
                client, defendant, director
        );
        caseFile.addExpense(new Expense(1, 101, "Copias certificadas ($5.00), notaría \"Norte\"",
                5.00, LocalDate.of(2026, 10, 12), false));
        caseFile.addEvidence(new Evidence(1, "Certificado de ingresos", "DOCUMENTAL",
                "C:\\casos\\ev1.pdf", LocalDate.of(2026, 10, 11)));

        jsonManager.saveCases(List.of(caseFile));
        List<CaseFile> reloaded = jsonManager.loadCases();
        assertEquals(1, reloaded.size());
        assertEquals(5.00, reloaded.get(0).calculateTotalDebt(), 0.001);
        assertEquals(1, reloaded.get(0).getEvidences().size());

        Path casesCsv = csvGenerator.exportCasesReport(reloaded);
        Path billingCsv = csvGenerator.exportBillingReport(reloaded);
        List<CaseFile> imported = csvGenerator.importCasesFromCsv(casesCsv);
        List<String[]> billingRows = csvGenerator.readCsvReport(billingCsv);

        assertEquals(1, imported.size());
        assertEquals("Comercializadora \"El Niño\", S.A.", imported.get(0).getClient().getName());
        assertEquals(2, billingRows.size());
        assertEquals("PENDIENTE", billingRows.get(1)[12]);
    }

    @Test
    public void testCsvExportsIncludeUtf8BomAccentsAndCsvInjectionProtection() throws Exception {
        Lawyer director = JsonFileManager.createDefaultDirector();
        Client client = new Client(2, "1715489632", "María José Peña",
                "0991234567", "mpena@correo.ec", "Av. España, Quito");
        Defendant defendant = new Defendant(2, "1708899441", "Jorge Ibáñez", "0994455667", "Quito");

        CaseFile caseFile = new CaseFile(
                205, "17203-2026-00888", "=cmd",
                "Procedimiento Sumario", LegalCategory.FAMILY, Priority.HIGH,
                "Unidad Judicial de Niñez y Familia",
                CaseStatus.ACTIVE, LocalDate.of(2026, 11, 15),
                client, defendant, director
        );
        caseFile.addExpense(new Expense(1, 205, "=cmd", 25.00, LocalDate.of(2026, 11, 16), false));

        Path casesCsv = csvGenerator.exportCasesReport(List.of(caseFile));
        Path billingCsv = csvGenerator.exportBillingReport(List.of(caseFile));

        byte[] casesBytes = Files.readAllBytes(casesCsv);
        byte[] billingBytes = Files.readAllBytes(billingCsv);

        // Verify UTF-8 BOM (EF BB BF) is written once at file start
        assertTrue(casesBytes.length >= 3);
        assertEquals((byte) 0xEF, casesBytes[0]);
        assertEquals((byte) 0xBB, casesBytes[1]);
        assertEquals((byte) 0xBF, casesBytes[2]);

        assertTrue(billingBytes.length >= 3);
        assertEquals((byte) 0xEF, billingBytes[0]);
        assertEquals((byte) 0xBB, billingBytes[1]);
        assertEquals((byte) 0xBF, billingBytes[2]);

        // Verify UTF-8 Spanish accents and ñ are preserved cleanly and BOM is stripped on read
        String casesText = new String(casesBytes, 3, casesBytes.length - 3, StandardCharsets.UTF_8);
        assertTrue(casesText.startsWith("ID Caso,Código de Juicio,"));
        assertTrue(casesText.contains("María José Peña"));
        assertTrue(casesText.contains("Niñez y Familia"));
        assertTrue(casesText.contains("'=cmd"));

        List<String[]> casesRows = csvGenerator.readCsvReport(casesCsv);
        assertEquals(2, casesRows.size());
        assertEquals("ID Caso", casesRows.get(0)[0]);
        assertEquals("Código de Juicio", casesRows.get(0)[1]);
        assertEquals("'=cmd", casesRows.get(1)[2]);
        assertEquals("María José Peña", casesRows.get(1)[9]);

        List<String[]> billingRows = csvGenerator.readCsvReport(billingCsv);
        assertEquals(2, billingRows.size());
        assertEquals("ID Caso", billingRows.get(0)[0]);
        assertEquals("María José Peña", billingRows.get(1)[2]);
        assertEquals("'=cmd", billingRows.get(1)[6]);
    }

    @Test
    public void testReportServiceExportsIndividualCaseBillingCsvWithBomTotalsAndStrictAudit() throws Exception {
        LegalSyncService service = new LegalSyncService(tempDir);
        service.authenticate("director@legalsync.ec", "admin123");

        Client client = service.registerClient("1715489632", "María José Peña",
                "0991234567", "mpena@correo.ec", "Av. España, Quito");
        Defendant defendant = service.getClientService().createValidatedDefendant(
                401, "1708899441", "Jorge Ibáñez", "0994455667", "Quito");
        Lawyer lawyer = service.getAuthenticationService().getLawyers().get(0);

        CaseFile created = service.getCaseService().registerCaseFile(
                401, "17203-2026-00401", "Demanda de Niñez",
                "Procedimiento Sumario", LegalCategory.FAMILY, Priority.HIGH,
                "Unidad Judicial de Familia", CaseStatus.ACTIVE,
                LocalDate.of(2026, 11, 20), client, defendant, lawyer);
        service.getCaseService().addExpense(
                created.getCaseId(), "Honorarios iniciales — año 2026", 120.00,
                LocalDate.of(2026, 11, 21), true);
        service.getCaseService().addExpense(
                created.getCaseId(), "=cmd", 35.50,
                LocalDate.of(2026, 11, 22), false);

        // 1. Verify write failure propagates exception and does NOT record audit entry
        Path directoryTarget = tempDir.resolve("blocked_dir");
        Files.createDirectories(directoryTarget);
        int auditCountBeforeFailure = service.getAuditLog().size();
        try {
            service.getReportService().exportCaseBillingCsv(created, directoryTarget);
            fail("Expected PersistenceException when destination path is a directory.");
        } catch (PersistenceException expected) {
            assertEquals("ERR-CSV-CASE-BILLING", expected.getErrorCode());
        }
        assertEquals("Audit log must not record failed CSV exports",
                auditCountBeforeFailure, service.getAuditLog().size());

        // 2. Verify successful export writes UTF-8 BOM, accents/ñ, sanitized formula, totals, and logs audit
        Path outputCsv = tempDir.resolve("reports").resolve("LegalSync_Facturacion_17203-2026-00401.csv");
        Path generated = service.getReportService().exportCaseBillingCsv(created, outputCsv);

        assertTrue(Files.exists(generated));
        byte[] rawBytes = Files.readAllBytes(generated);
        assertTrue(rawBytes.length >= 3);
        assertEquals((byte) 0xEF, rawBytes[0]);
        assertEquals((byte) 0xBB, rawBytes[1]);
        assertEquals((byte) 0xBF, rawBytes[2]);

        String csvText = new String(rawBytes, 3, rawBytes.length - 3, StandardCharsets.UTF_8);
        assertTrue(csvText.startsWith("Fecha,Descripción del Gasto,Monto (USD),Estado"));
        assertTrue(csvText.contains("Honorarios iniciales — año 2026"));
        assertTrue(csvText.contains("María José Peña"));
        assertTrue(csvText.contains("'=cmd"));
        assertTrue(csvText.contains("155.50"));
        assertTrue(csvText.contains("120.00"));
        assertTrue(csvText.contains("35.50"));
        assertTrue(csvText.contains("PENDIENTE"));

        List<AuditEntry> audits = service.getAuditLog();
        assertEquals(auditCountBeforeFailure + 1, audits.size());
        assertTrue(audits.get(audits.size() - 1).getAction().contains("EXPORT_CASE_BILLING_CSV"));
    }

    @Test
    public void testMultiLawyerCsvExportSanitizationAndImportRoundTrip() throws Exception {
        jsonManager.initializeStorage();
        Lawyer director = JsonFileManager.createDefaultDirector();
        Lawyer partner = new Lawyer(2, "Dra. Verónica Núñez", "socia@legalsync.ec",
                "admin123", ec.edu.espe.legalsync.model.Role.PARTNER, true, "Socia Principal", "MAT-17-2021-088");
        Client client = new Client(10, "1715489632", "María José Peña",
                "0991234567", "mpena@correo.ec", "Av. España, Quito");
        Defendant defendant = new Defendant(10, "1708899441", "Jorge Ibáñez", "0994455667", "Quito");

        CaseFile multiCase = new CaseFile(
                310, "17203-2026-00310", "Juicio con equipo legal",
                "Ordinario", LegalCategory.CIVIL, Priority.HIGH,
                "Unidad Judicial Civil Quito", CaseStatus.ACTIVE,
                LocalDate.of(2026, 11, 25), client, defendant,
                List.of(director, partner)
        );

        Path casesCsv = csvGenerator.exportCasesReport(List.of(multiCase));
        List<String[]> rows = csvGenerator.readCsvReport(casesCsv);
        assertEquals("Abogados Asignados", rows.get(0)[11]);
        assertEquals("Director Principal, Dra. Verónica Núñez", rows.get(1)[11]);

        List<CaseFile> imported = csvGenerator.importCasesFromCsv(casesCsv);
        assertEquals(1, imported.size());
        assertEquals(2, imported.get(0).getAssignedLawyers().size());
        assertEquals("Director Principal, Dra. Verónica Núñez", imported.get(0).getAssignedLawyersDisplay());
    }
}
