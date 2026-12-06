package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Live MongoDB Atlas verification runner that pings the configured cluster,
 * initializes and synchronizes all 10 collections in {@code legalsync_db},
 * performs a real case + expense round-trip check, and displays the document
 * count of every collection in a formatted console table.
 *
 * @author CodeLex Team, ESPE
 */
public class MongoAtlasVerification {

    public static void main(String[] args) {
        Path baseDir = (args != null && args.length > 0) ? Path.of(args[0]) : Path.of("");

        System.out.println("==========================================================================");
        System.out.println("  VERIFICACIÓN FASE 5: CONEXIÓN A MONGODB ATLAS (10 COLECCIONES)          ");
        System.out.println("==========================================================================");

        if (!MongoConnectionManager.isConfigured(baseDir)) {
            Path configPath = baseDir.resolve(MongoConnectionManager.CONFIG_DIRECTORY)
                    .resolve(MongoConnectionManager.CONFIG_FILE_NAME);
            System.out.println("\n[AVISO] No se detectó configuración activa de MongoDB Atlas.");
            System.out.println("Para ejecutar la prueba real en la nube, configure UNA de estas opciones:");
            System.out.println("  1) Variable de entorno: " + MongoConnectionManager.ENV_MONGO_URI);
            System.out.println("  2) Archivo local protegido por .gitignore: " + configPath.toAbsolutePath());
            System.out.println("     (Use config/mongo.properties.example como plantilla).");
            return;
        }

        try (MongoFileManager mongoStorage = new MongoFileManager(baseDir)) {
            MongoConnectionManager conn = mongoStorage.getConnectionManager();
            System.out.println("\n[1] Fuente de configuración: " + conn.getConfigSource());
            System.out.println("    URI (protegida)        : " + conn.getMaskedUri());
            System.out.println("    Base de datos          : " + conn.getDatabaseName());

            boolean pingOk = conn.ping();
            System.out.println("\n[2] Ping al clúster MongoDB Atlas (ServerApiVersion.V1): "
                    + (pingOk ? "EXITOSO (OK)" : "FALLIDO"));
            if (!pingOk) {
                throw new IllegalStateException("El comando ping no retornó estado exitoso.");
            }

            mongoStorage.initializeStorage();
            System.out.println("[3] Inicialización automática y sincronización de 10 colecciones completada.");

            // Perform a real round-trip insert/read verification on a temporary case with expenses
            List<CaseFile> originalCases = mongoStorage.loadCases();
            List<CaseFile> withTestCase = new ArrayList<>(originalCases);
            int probeId = 9999;
            withTestCase.removeIf(cf -> cf.getCaseId() == probeId);

            Client probeClient = new Client(999, "1799999999", "Cliente Verificación Atlas",
                    "0990009999", "verificacion@legalsync.ec", "Quito, Ecuador");
            Defendant probeDefendant = new Defendant(999, "1788888888", "Demandado Verificación Atlas",
                    "0980008888", "Quito, Ecuador");
            Lawyer probeLawyer = JsonFileManager.createDefaultDirector();
            CaseFile probeCase = new CaseFile(
                    probeId, "17203-2026-99999", "Caso temporal de verificación en Atlas",
                    "Sumario", LegalCategory.CIVIL, Priority.LOW, "Unidad Judicial Civil Quito",
                    CaseStatus.ACTIVE, LocalDate.now(), probeClient, probeDefendant, probeLawyer
            );
            probeCase.addExpense(new Expense(1, probeId, "Tasa de verificación en la nube", 12.75, LocalDate.now(), false));
            probeCase.addExpense(new Expense(2, probeId, "Arancel pagado de verificación", 25.00, LocalDate.now(), true));
            withTestCase.add(probeCase);

            mongoStorage.saveCases(withTestCase);
            List<CaseFile> reloadedCases = mongoStorage.loadCases();
            CaseFile foundProbe = reloadedCases.stream()
                    .filter(cf -> cf.getCaseId() == probeId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No se encontró el caso de verificación en Atlas."));

            double debt = foundProbe.calculateTotalDebt();
            if (Math.abs(debt - 12.75) > 0.001) {
                throw new IllegalStateException("La deuda recuperada desde Atlas no coincide: " + debt);
            }
            System.out.println(String.format(Locale.US,
                    "[4] Prueba de escritura/lectura en Atlas verificada: Caso #%d recuperado con deuda=$%.2f.",
                    foundProbe.getCaseId(), debt));

            // Clean up temporary probe case so Atlas remains with clean realistic records
            mongoStorage.saveCases(originalCases);

            Map<String, Long> counts = mongoStorage.getCollectionDocumentCounts();
            List<String[]> rows = new ArrayList<>();
            int idx = 1;
            for (Map.Entry<String, Long> entry : counts.entrySet()) {
                rows.add(new String[]{
                        String.valueOf(idx++),
                        entry.getKey(),
                        String.valueOf(entry.getValue()),
                        entry.getValue() > 0 ? "ACTIVA CON REGISTROS" : "VACÍA"
                });
            }
            ConsoleTableFormatter.printTable(
                    "CONTEO DE DOCUMENTOS EN MONGODB ATLAS (" + conn.getDatabaseName() + ")",
                    new String[]{"#", "Colección", "Documentos", "Estado"},
                    rows,
                    32
            );

            System.out.println("\n[OK] VERIFICACIÓN EN MONGODB ATLAS COMPLETADA EXITOSAMENTE.");
        } catch (LegalSyncException | RuntimeException e) {
            System.err.println("\n[ERROR DE CONEXIÓN MONGODB ATLAS] " + e.getMessage());
            System.exit(1);
        }
    }
}
