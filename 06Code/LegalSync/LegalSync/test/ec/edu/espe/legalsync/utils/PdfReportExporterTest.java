package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.DeadlineType;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.service.LegalSyncService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests verifying pure-Java PDF 1.4 export, multi-page pagination, valid
 * {@code %PDF-1.4} header and cross-reference structure, and audit logging via
 * {@code ReportService}.
 *
 * @author CodeLex Team, ESPE
 */
public class PdfReportExporterTest {

    private Path tempDir;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("legalsync-pdf-test-");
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
    public void testExportsValidMultiPagePdf14FileWithoutExternalLibraries() throws Exception {
        String[] headers = {"ID", "Código Juicio", "Cliente", "Categoría", "Estado", "Deuda (USD)"};
        List<String[]> rows = new ArrayList<>();
        for (int i = 1; i <= 45; i++) {
            rows.add(new String[]{
                String.valueOf(100 + i),
                "17203-2026-00" + String.format("%03d", i),
                "María José Peña #" + i + " (vs. Ibáñez)",
                "Niñez y Familia",
                (i % 2 == 0) ? "ACTIVO" : "PASIVO",
                String.format("$%.2f", i * 12.50)
            });
        }
        List<String> summary = List.of(
                "Total de expedientes evaluados: 45",
                "Total consolidado de deuda: $12937.50"
        );

        Path pdfOut = tempDir.resolve("reports").resolve("expedientes_oficial.pdf");
        Path created = PdfReportExporter.exportTableToPdf(
                pdfOut,
                "Reporte Consolidado de Expedientes Judiciales",
                "Director Principal (director@legalsync.ec)",
                headers,
                rows,
                summary
        );

        assertTrue(Files.exists(created));
        byte[] bytes = Files.readAllBytes(created);
        assertTrue("El archivo PDF generado no puede estar vacío.", bytes.length > 500);

        String asciiText = new String(bytes, StandardCharsets.ISO_8859_1);
        assertTrue("El archivo debe iniciar con cabecera %PDF-1.4", asciiText.startsWith("%PDF-1.4"));
        assertTrue("El PDF debe incluir tabla xref", asciiText.contains("\nxref\n"));
        assertTrue("El PDF debe finalizar con %%EOF", asciiText.trim().endsWith("%%EOF"));
        assertTrue("El PDF debe contener múltiples páginas para 45 filas",
                asciiText.contains("Página 2 de "));
    }

    @Test
    public void testReportServiceExportsPdfAndLogsAuditEntry() throws IOException, LegalSyncException {
        LegalSyncService service = new LegalSyncService(tempDir);
        service.authenticate("director@legalsync.ec", "admin123");

        Path pdfOut = tempDir.resolve("reports").resolve("facturacion_oficial.pdf");
        Path generated = service.getReportService().exportReportToPdf(
                pdfOut,
                "Reporte de Facturación y Deudas",
                new String[]{"ID Caso", "Cliente", "Deuda Pendiente", "Estado"},
                java.util.Collections.singletonList(new String[]{"101", "María José Peña", "$20.00", "PENDIENTE"}),
                List.of("Total pendiente: $20.00")
        );

        assertTrue(Files.exists(generated));
        String header = Files.readString(generated, StandardCharsets.ISO_8859_1);
        assertTrue(header.startsWith("%PDF-1.4"));

        List<AuditEntry> audits = service.getAuditLog();
        assertTrue(audits.stream().anyMatch(a ->
                a.getAction() != null && a.getAction().startsWith("EXPORT_PDF_REPORT")));
    }

    @Test
    public void testExportCaseDossierPdfGeneratesValidPdfAndAuditEntry() throws Exception {
        LegalSyncService service = new LegalSyncService(tempDir);
        service.authenticate("director@legalsync.ec", "admin123");

        Client client = service.registerClient("1715489632", "María José Peña",
                "0991234567", "mpena@correo.ec", "Av. 6 de Diciembre, Quito");
        Defendant def = service.getClientService().createValidatedDefendant(
                201, "1708899441", "Jorge Luis Ibáñez", "0994455667", "Carcelén, Quito");
        Lawyer lawyer = service.getAuthenticationService().getLawyers().get(0);

        CaseFile created = service.getCaseService().registerCaseFile(
                201, "17203-2026-00999", "Juicio Ejecutivo de Cobro",
                "Procedimiento Ejecutivo", LegalCategory.CIVIL, Priority.HIGH,
                "Unidad Judicial Civil Quito", CaseStatus.ACTIVE,
                LocalDate.of(2026, 11, 1), client, def, lawyer);
        service.getCaseService().addDeadline(
                created.getCaseId(), "Audiencia Única", "Presentar pruebas documentales",
                DeadlineType.HEARING, LocalDate.of(2026, 12, 15), lawyer.getEmail());
        service.getCaseService().addExpense(
                created.getCaseId(), "Tasa judicial", 45.00, LocalDate.of(2026, 11, 2), false);

        Path pdfOut = tempDir.resolve("reports").resolve("LegalSync_Expediente_17203-2026-00999.pdf");
        Path generated = service.getReportService().exportCaseDossierPdf(created, pdfOut);

        assertTrue(Files.exists(generated));
        String content = Files.readString(generated, StandardCharsets.ISO_8859_1);
        assertTrue(content.startsWith("%PDF-1.4"));
        assertTrue(content.contains("17203-2026-00999"));
        assertTrue(content.contains("Audiencia"));
        assertTrue(content.trim().endsWith("%%EOF"));

        List<AuditEntry> audits = service.getAuditLog();
        assertTrue(audits.stream().anyMatch(a ->
                a.getAction() != null && a.getAction().contains("EXPORT_CASE_DOSSIER_PDF")));
    }

    @Test
    public void testExportCaseBillingPdfGeneratesValidPdfAndAuditEntry() throws Exception {
        LegalSyncService service = new LegalSyncService(tempDir);
        service.authenticate("director@legalsync.ec", "admin123");

        Client client = service.registerClient("1715489632", "María José Peña",
                "0991234567", "mpena@correo.ec", "Av. 6 de Diciembre, Quito");
        Defendant def = service.getClientService().createValidatedDefendant(
                202, "1708899441", "Jorge Luis Ibáñez", "0994455667", "Carcelén, Quito");
        Lawyer lawyer = service.getAuthenticationService().getLawyers().get(0);

        CaseFile created = service.getCaseService().registerCaseFile(
                202, "17203-2026-01010", "Demanda de Alimentos",
                "Procedimiento Sumario", LegalCategory.FAMILY, Priority.MEDIUM,
                "Unidad Judicial Familia Norte", CaseStatus.ACTIVE,
                LocalDate.of(2026, 11, 5), client, def, lawyer);
        service.getCaseService().addExpense(
                created.getCaseId(), "Honorarios iniciales", 150.00, LocalDate.of(2026, 11, 6), true);
        service.getCaseService().addExpense(
                created.getCaseId(), "Copias certificadas", 18.50, LocalDate.of(2026, 11, 8), false);

        Path pdfOut = tempDir.resolve("reports").resolve("LegalSync_Facturacion_17203-2026-01010.pdf");
        Path generated = service.getReportService().exportCaseBillingPdf(created, pdfOut);

        assertTrue(Files.exists(generated));
        String content = Files.readString(generated, StandardCharsets.ISO_8859_1);
        assertTrue(content.startsWith("%PDF-1.4"));
        assertTrue(content.contains("17203-2026-01010"));
        assertTrue(content.contains("168.50"));
        assertTrue(content.contains("18.50"));
        assertTrue(content.trim().endsWith("%%EOF"));

        List<AuditEntry> audits = service.getAuditLog();
        assertTrue(audits.stream().anyMatch(a ->
                a.getAction() != null && a.getAction().contains("EXPORT_CASE_BILLING_PDF")));
    }

    @Test
    public void testExportCaseDossierPdfIncludesAllAssignedLawyers() throws Exception {
        LegalSyncService service = new LegalSyncService(tempDir);
        service.authenticate("director@legalsync.ec", "admin123");

        Client client = service.registerClient("1715489632", "María José Peña",
                "0991234567", "mpena@correo.ec", "Av. 6 de Diciembre, Quito");
        Defendant def = service.getClientService().createValidatedDefendant(
                203, "1708899441", "Jorge Luis Ibáñez", "0994455667", "Carcelén, Quito");
        List<Lawyer> lawyers = service.getAuthenticationService().getLawyers();
        assertTrue(lawyers.size() >= 2);
        Lawyer first = lawyers.get(0);
        Lawyer second = lawyers.get(1);

        CaseFile created = service.getCaseService().registerCaseFile(
                203, "17203-2026-01020", "Juicio con Varios Abogados",
                "Procedimiento Ordinario", LegalCategory.CIVIL, Priority.HIGH,
                "Unidad Judicial Civil Quito", CaseStatus.ACTIVE,
                LocalDate.of(2026, 11, 10), client, def, List.of(first, second));

        Path pdfOut = tempDir.resolve("reports").resolve("LegalSync_Expediente_Multi.pdf");
        Path generated = service.getReportService().exportCaseDossierPdf(created, pdfOut);

        assertTrue(Files.exists(generated));
        String content = Files.readString(generated, StandardCharsets.ISO_8859_1);
        assertTrue(content.startsWith("%PDF-1.4"));
        assertTrue(content.contains(first.getEmail()));
        assertTrue(content.contains(second.getEmail()));
        assertTrue(content.trim().endsWith("%%EOF"));
    }

    @Test
    public void testGeneratedPdfsEmbedWatermarkXObjectValidXrefAndPreserveText() throws Exception {
        LegalSyncService service = new LegalSyncService(tempDir);
        service.authenticate("director@legalsync.ec", "admin123");

        Client client = service.registerClient("1715489632", "María José Peña",
                "0991234567", "mpena@correo.ec", "Av. 6 de Diciembre, Quito");
        Defendant def = service.getClientService().createValidatedDefendant(
                204, "1708899441", "Jorge Luis Ibáñez", "0994455667", "Carcelén, Quito");
        List<Lawyer> lawyers = service.getAuthenticationService().getLawyers();
        assertTrue(lawyers.size() >= 2);
        Lawyer first = lawyers.get(0);
        Lawyer second = lawyers.get(1);

        CaseFile created = service.getCaseService().registerCaseFile(
                204, "17203-2026-01024", "Juicio Marca de Agua",
                "Procedimiento Ordinario", LegalCategory.CIVIL, Priority.HIGH,
                "Unidad Judicial Civil Quito", CaseStatus.ACTIVE,
                LocalDate.of(2026, 11, 12), client, def, List.of(first, second));

        Path dossierPdf = tempDir.resolve("reports").resolve("dossier_watermark.pdf");
        service.getReportService().exportCaseDossierPdf(created, dossierPdf);
        String dossierText = Files.readString(dossierPdf, StandardCharsets.ISO_8859_1);

        assertValidPdfWithWatermarkAndXref(dossierText);
        assertTrue(dossierText.contains("17203-2026-01024"));
        assertTrue(dossierText.contains(first.getEmail()));
        assertTrue(dossierText.contains(second.getEmail()));

        Path tablePdf = tempDir.resolve("reports").resolve("tabla_watermark.pdf");
        PdfReportExporter.exportTableToPdf(
                tablePdf,
                "Listado Consolidado con Marca de Agua",
                "Director Principal (director@legalsync.ec)",
                new String[]{"ID", "Juicio", "Abogados"},
                java.util.Collections.singletonList(new String[]{"204", "17203-2026-01024", created.getAssignedLawyersDisplay()}),
                List.of("Total de expedientes: 1")
        );
        String tableText = Files.readString(tablePdf, StandardCharsets.ISO_8859_1);
        assertValidPdfWithWatermarkAndXref(tableText);
        assertTrue(tableText.contains("Listado Consolidado con Marca de Agua"));
        assertTrue(tableText.contains("17203-2026-01024"));
    }

    private static void assertValidPdfWithWatermarkAndXref(String pdfText) {
        assertTrue("Header %PDF-1.4 expected", pdfText.startsWith("%PDF-1.4"));
        assertTrue("Trailer %%EOF expected", pdfText.trim().endsWith("%%EOF"));
        assertTrue("Watermark Image XObject expected", pdfText.contains("/Type /XObject /Subtype /Image"));
        assertTrue("JPEG DCTDecode filter expected", pdfText.contains("/Filter /DCTDecode"));
        assertTrue("DeviceRGB color space expected", pdfText.contains("/ColorSpace /DeviceRGB"));
        assertTrue("Page resource WatermarkLogo expected", pdfText.contains("/XObject << /WatermarkLogo 5 0 R >>"));

        int drawIndex = pdfText.indexOf("/WatermarkLogo Do");
        assertTrue("Watermark drawing operator '/WatermarkLogo Do' expected", drawIndex > 0);
        int streamStart = pdfText.indexOf("stream\n", pdfText.indexOf("7 0 obj"));
        int firstBtAfterStream = pdfText.indexOf("BT ", streamStart);
        assertTrue("Watermark must be drawn before page text blocks", drawIndex > streamStart && drawIndex < firstBtAfterStream);

        int startxrefMarker = pdfText.lastIndexOf("startxref\n");
        assertTrue("startxref marker expected", startxrefMarker > 0);
        int eofMarker = pdfText.indexOf("\n%%EOF", startxrefMarker);
        int xrefOffset = Integer.parseInt(pdfText.substring(startxrefMarker + "startxref\n".length(), eofMarker).trim());
        assertTrue("xref must start at exact startxref byte offset", pdfText.startsWith("xref\n", xrefOffset));

        int trailerIdx = pdfText.indexOf("trailer\n", xrefOffset);
        String[] xrefLines = pdfText.substring(xrefOffset, trailerIdx).split("\n");
        assertTrue("xref table must contain header + free entry + objects", xrefLines.length > 6);
        assertEquals("xref", xrefLines[0].trim());
        String[] headerParts = xrefLines[1].trim().split("\\s+");
        int totalEntries = Integer.parseInt(headerParts[1]);
        assertEquals(totalEntries + 2, xrefLines.length);

        for (int objId = 1; objId < totalEntries; objId++) {
            String entryLine = xrefLines[objId + 2].trim();
            int objOffset = Integer.parseInt(entryLine.substring(0, 10));
            assertTrue("Object " + objId + " must start at exact xref offset " + objOffset,
                    pdfText.startsWith(objId + " 0 obj\n", objOffset));
        }
    }
}
