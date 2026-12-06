package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.DeadlineType;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Document;
import ec.edu.espe.legalsync.model.Evidence;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalAssistant;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.Secretary;
import ec.edu.espe.legalsync.model.User;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Console verification utility for persistence validating R-003 auto-recovery,
 * polymorphic Gson JSON persistence in UTF-8, full CaseFile object graph
 * round-trip, and RFC 4180 CSV export/read/import.
 *
 * @author CodeLex Team, ESPE
 */
public class PersistenceVerification {

    public static void main(String[] args) {
        System.out.println("======================================================================");
        System.out.println("  VERIFICACIÓN DE PERSISTENCIA JSON (GSON) Y REPORTES CSV             ");
        System.out.println("======================================================================");

        try {
            Path baseDir = (args != null && args.length > 0) ? Path.of(args[0]) : Path.of("");
            JsonFileManager storage = new JsonFileManager(baseDir);
            CsvReportGenerator csvGenerator = new CsvReportGenerator(storage.getReportsDirectory());

            storage.initializeStorage();
            List<User> initialUsers = storage.loadUsers();
            System.out.println("\n[1] Inicialización automática (SRS R-003) completada.");
            System.out.println("    Usuarios iniciales detectados: " + initialUsers.size());
            User defaultDirector = initialUsers.get(0);
            assertCondition(defaultDirector instanceof Lawyer, "El usuario por defecto debe ser instancia de Lawyer.");
            assertCondition(defaultDirector.getRole() == Role.DIRECTOR, "El rol por defecto debe ser DIRECTOR.");
            assertCondition(defaultDirector.login(JsonFileManager.DEFAULT_DIRECTOR_EMAIL, JsonFileManager.DEFAULT_DIRECTOR_PASSWORD),
                    "El login del Director por defecto debe funcionar.");

            List<User> usersToSave = JsonFileManager.createDefaultUsers();
            storage.saveUsers(usersToSave);
            List<User> reloadedUsers = storage.loadUsers();
            assertCondition(reloadedUsers.size() == 6, "Se esperaban 6 usuarios recargados.");
            assertCondition(reloadedUsers.get(4) instanceof LegalAssistant, "LEGAL_ASSISTANT debe deserializarse como LegalAssistant.");
            assertCondition(reloadedUsers.get(5) instanceof Secretary && !reloadedUsers.get(5).hasPermission("WRITE"),
                    "SECRETARY debe deserializarse como Secretary con solo lectura.");
            System.out.println("[2] Persistencia polimórfica de usuarios (data/users.json) verificada: " + reloadedUsers.size() + " cuentas.");

            Lawyer director = (Lawyer) reloadedUsers.get(0);
            Lawyer partner = (Lawyer) reloadedUsers.get(1);

            List<Client> clientsToSave = new ArrayList<>();
            Client client1 = new Client(1, "1715489632", "María José Peña", "0991234567",
                    "mpena@correo.ec", "Av. 6 de Diciembre y Eloy Alfaro, Quito");
            Client client2 = new Client(2, "1790012345001", "Comercializadora \"El Niño\", S.A.", "0987654321",
                    "legal@elnino.ec", "Calle España N12-45, Quito");
            clientsToSave.add(client1);
            clientsToSave.add(client2);
            storage.saveClients(clientsToSave);
            assertCondition(storage.loadClients().size() == 2, "Se esperaban 2 clientes recargados.");
            System.out.println("[3] Persistencia de clientes (data/clients.json) verificada.");

            Defendant defendant1 = new Defendant(1, "1708899441", "Jorge Luis Ibáñez", "0994455667", "Sector Carcelén, Quito");
            Defendant defendant2 = new Defendant(2, "1722334455", "Transportes Rápidos Cía. Ltda.", "022456789", "Av. Maldonado, Quito");

            CaseFile case1 = new CaseFile(
                    101, "17203-2026-00451", "Demanda de alimentos — Peña vs. Ibáñez",
                    "Procedimiento Sumario", LegalCategory.FAMILY, Priority.HIGH,
                    "Unidad Judicial de Familia, Niñez y Adolescencia Norte",
                    CaseStatus.ACTIVE, LocalDate.of(2026, 10, 10),
                    client1, defendant1, partner
            );
            case1.addExpense(new Expense(1, 101, "Copias certificadas ($5.00), notaría \"Norte\"", 5.00, LocalDate.of(2026, 10, 12), false));
            case1.addExpense(new Expense(2, 101, "Tasa de citación judicial y movilización", 18.50, LocalDate.of(2026, 10, 15), false));
            case1.addExpense(new Expense(3, 101, "Honorario inicial por patrocinio legal", 120.00, LocalDate.of(2026, 10, 10), true));
            case1.addDeadline(new Deadline(1, 101, "Audiencia única de alimentos", "Presentar rol de pagos y testigos",
                    DeadlineType.HEARING, LocalDate.now().plusDays(12), "asistente@legalsync.ec", false));
            case1.addDocument(new Document(1, "Demanda_Alimentos_Peña.pdf", "PDF",
                    "C:\\expedientes\\101\\Demanda_Alimentos_Peña.pdf", LocalDate.of(2026, 10, 10)));
            case1.addEvidence(new Evidence(1, "Certificado de nacimiento y comprobante de ingresos ($)",
                    "DOCUMENTAL", "C:\\expedientes\\101\\evidencia_ingresos.pdf", LocalDate.of(2026, 10, 11)));

            CaseFile case2 = new CaseFile(
                    102, "17230-2026-01109", "Reclamo laboral por despido intempestivo",
                    "Procedimiento Sumario", LegalCategory.LABOR, Priority.MEDIUM,
                    "Unidad Judicial de Trabajo con sede en Quito",
                    CaseStatus.PASSIVE, LocalDate.of(2026, 9, 5),
                    client2, defendant2, director
            );
            case2.addExpense(new Expense(1, 102, "Liquidación y cálculo actuarial", 45.00, LocalDate.of(2026, 9, 8), true));

            List<CaseFile> casesToSave = List.of(case1, case2);
            storage.saveCases(casesToSave);

            List<CaseFile> reloadedCases = storage.loadCases();
            assertCondition(reloadedCases.size() == 2, "Se esperaban 2 casos recargados.");
            System.out.println(String.format(Locale.US,
                    "[4] Persistencia de casos (data/cases.json) verificada: deuda caso #101 = $%.2f.",
                    reloadedCases.get(0).calculateTotalDebt()));

            List<AuditEntry> auditToSave = List.of(
                    new AuditEntry(LocalDateTime.now().minusMinutes(5), director.getEmail(), Role.DIRECTOR,
                            "INITIALIZE_USERS_AND_ROLES", "N/A"),
                    new AuditEntry(LocalDateTime.now(), partner.getEmail(), Role.PARTNER,
                            "REGISTER_CASE [FAMILY | ACTIVE]", case1.getDocketNumber())
            );
            storage.saveAuditLog(auditToSave);
            assertCondition(storage.loadAuditLog().size() == 2, "Se esperaban 2 registros de auditoría.");
            System.out.println("[5] Persistencia de auditoría (data/audit_log.json) verificada.");

            Path casesCsv = csvGenerator.exportCasesReport(reloadedCases);
            Path billingCsv = csvGenerator.exportBillingReport(reloadedCases);
            assertCondition(csvGenerator.importCasesFromCsv(casesCsv).size() == 2, "Importación CSV debe reconstruir 2 casos.");
            assertCondition(csvGenerator.readCsvReport(billingCsv).size() == 5, "billing_report.csv debe contener 5 filas.");
            System.out.println("[6] Reportes CSV verificados: " + casesCsv + " y " + billingCsv);
            System.out.println("\n[OK] VERIFICACIÓN DE PERSISTENCIA EXITOSA.");
        } catch (LegalSyncException | AssertionError e) {
            System.err.println("\n[ERROR DE VERIFICACIÓN] " + e.getMessage());
            System.exit(1);
        }
    }

    private static void assertCondition(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
