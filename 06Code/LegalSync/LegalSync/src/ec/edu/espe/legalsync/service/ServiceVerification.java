package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.AuthenticationException;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.UnauthorizedActionException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Deadline;
import ec.edu.espe.legalsync.model.DeadlineType;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Expense;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.utils.ConsoleTableFormatter;
import ec.edu.espe.legalsync.utils.JsonFileManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * End-to-end verification runner for Phase 3 testing all 9 functional
 * requirements (FR-001 through FR-009), strict RBAC enforcement (DIRECTOR
 * exclusivity and SECRETARY read-only restriction), chronological calendar
 * ordering, debt recalculation, audit logging, and CSV report generation.
 *
 * @author CodeLex Team, ESPE
 */
public class ServiceVerification {

    public static void main(String[] args) {
        System.out.println("==========================================================================");
        System.out.println("  VERIFICACIÓN INTEGRAL FASE 3: SERVICIOS DE NEGOCIO Y RBAC (FR-001..009) ");
        System.out.println("==========================================================================");

        try {
            Path baseDir = (args != null && args.length > 0) ? Path.of(args[0]) : Path.of("");

            // Reset users.json to verify clean default initialization of real accounts
            Path usersFile = baseDir.resolve(JsonFileManager.DATA_DIRECTORY).resolve(JsonFileManager.USERS_FILE);
            Path clientsFile = baseDir.resolve(JsonFileManager.DATA_DIRECTORY).resolve(JsonFileManager.CLIENTS_FILE);
            Path casesFile = baseDir.resolve(JsonFileManager.DATA_DIRECTORY).resolve(JsonFileManager.CASES_FILE);
            Path auditFile = baseDir.resolve(JsonFileManager.DATA_DIRECTORY).resolve(JsonFileManager.AUDIT_FILE);
            Files.deleteIfExists(usersFile);
            Files.deleteIfExists(clientsFile);
            Files.deleteIfExists(casesFile);
            Files.deleteIfExists(auditFile);

            LegalSyncService app = new LegalSyncService(baseDir);
            AuthenticationService auth = app.getAuthenticationService();
            ClientService clientService = app.getClientService();
            CaseService caseService = app.getCaseService();
            SearchEngine search = app.getSearchEngine();
            AuditService auditService = app.getAuditService();
            ReportService reportService = app.getReportService();

            // [FR-002] Real login credentials from data/users.json
            User director = auth.login("director@legalsync.ec", "admin123");
            assertCondition(director.getRole() == Role.DIRECTOR, "Debe iniciar sesión como DIRECTOR.");
            System.out.println("\n[FR-002] Login verificado: " + director.getEmail() + " [" + director.getRole().getDisplayName() + "]");

            // [FR-001] Director creates user, assigns role, disables and re-enables account
            User createdStaff = auth.registerOrUpdateUser("Abg. Lucía Herrera", "lherrera@legalsync.ec",
                    "clave2026", Role.JUNIOR_LAWYER, true, "MAT-17-2026-309");
            assertCondition(createdStaff.getRole() == Role.JUNIOR_LAWYER, "Rol creado debe ser JUNIOR_LAWYER.");
            User promoted = auth.assignUserRole("lherrera@legalsync.ec", Role.ASSOCIATE_LAWYER);
            assertCondition(promoted.getRole() == Role.ASSOCIATE_LAWYER, "Rol actualizado debe ser ASSOCIATE_LAWYER.");
            auth.setUserActiveStatus("lherrera@legalsync.ec", false);
            auth.logout();

            // Disabled account must be rejected
            boolean disabledBlocked = false;
            try {
                auth.login("lherrera@legalsync.ec", "clave2026");
            } catch (AuthenticationException expected) {
                disabledBlocked = true;
            }
            assertCondition(disabledBlocked, "Cuenta deshabilitada debe ser rechazada en login.");

            // Re-login as Director and re-enable account
            auth.login("director@legalsync.ec", "admin123");
            auth.setUserActiveStatus("lherrera@legalsync.ec", true);
            System.out.println("[FR-001] Gestión de roles por Director y bloqueo de cuenta deshabilitada verificados.");

            // [FR-003] Register and update clients + validate defendants
            Client client1 = clientService.registerClient("1715489632", "María José Peña", "0991234567",
                    "mpena@correo.ec", "Av. 6 de Diciembre, Quito");
            clientService.updateClient(client1.getClientId(), null, "0999888777", "mpena.nuevo@correo.ec", null);
            Client client2 = clientService.registerClient("1790012345001", "Comercializadora \"El Niño\", S.A.",
                    "0987654321", "legal@elnino.ec", "Calle España N12-45, Quito");
            Defendant def1 = clientService.createValidatedDefendant(1, "1708899441", "Jorge Luis Ibáñez",
                    "0994455667", "Carcelén, Quito");
            Defendant def2 = clientService.createValidatedDefendant(2, "1722334455", "Transportes Rápidos Cía. Ltda.",
                    "022456789", "Av. Maldonado, Quito");
            assertCondition(clientService.getAllClients().size() == 2, "Deben existir 2 clientes persistidos.");
            System.out.println("[FR-003] Registro y actualización de clientes y demandados verificados.");

            // [FR-004] Register & classify cases + update status
            Lawyer partner = (Lawyer) auth.findUserByEmail("socia@legalsync.ec");
            CaseFile case1 = caseService.registerCaseFile(
                    101, "17203-2026-00451", "Demanda de alimentos — Peña vs. Ibáñez",
                    "Procedimiento Sumario", LegalCategory.FAMILY, Priority.HIGH,
                    "Unidad Judicial de Familia Norte Quito", CaseStatus.ACTIVE,
                    LocalDate.of(2026, 10, 10), client1, def1, partner);
            CaseFile case2 = caseService.registerCaseFile(
                    102, "17230-2026-01109", "Reclamo laboral por despido intempestivo",
                    "Procedimiento Sumario", LegalCategory.LABOR, Priority.MEDIUM,
                    "Unidad Judicial de Trabajo Quito", CaseStatus.ACTIVE,
                    LocalDate.of(2026, 9, 5), client2, def2, (Lawyer) director);
            caseService.updateCaseStatus(102, CaseStatus.PASSIVE, Priority.LOW);
            assertCondition(case2.getStatus() == CaseStatus.PASSIVE, "El caso 102 debe cambiar a PASSIVE.");
            System.out.println("[FR-004] Registro, clasificación y cambio de estado ACTIVE/PASSIVE verificados.");

            // [FR-006] Expenses, debt recalculation & PAID IN FULL transition
            Expense exp1 = caseService.addExpense(101, "Copias certificadas ($5.00), notaría \"Norte\"", 5.00,
                    LocalDate.of(2026, 10, 12), false);
            caseService.addExpense(101, "Tasa de citación judicial", 15.00, LocalDate.of(2026, 10, 15), false);
            caseService.addExpense(101, "Honorario inicial", 100.00, LocalDate.of(2026, 10, 10), true);
            assertCondition(Math.abs(case1.calculateTotalDebt() - 20.00) < 0.001, "Deuda caso 101 debe ser $20.00.");
            assertCondition("PENDIENTE".equals(caseService.getCaseDebtStatusLabel(101)), "Estado caso 101 debe ser PENDIENTE.");

            Expense expCase2 = caseService.addExpense(102, "Cálculo de liquidación laboral", 45.00,
                    LocalDate.of(2026, 9, 8), false);
            caseService.markExpenseAsPaid(102, expCase2.getExpenseId());
            assertCondition(case2.isPaidInFull(), "Caso 102 debe estar PAGADO EN SU TOTALIDAD.");
            assertCondition("PAGADO EN SU TOTALIDAD".equals(caseService.getCaseDebtStatusLabel(102)),
                    "Etiqueta de deuda caso 102 debe ser PAGADO EN SU TOTALIDAD.");
            System.out.println(String.format(Locale.US,
                    "[FR-006] Gastos y deudas verificados: Caso #101 deuda=$%.2f (%s) | Caso #102 deuda=$%.2f (%s) [Gasto #%d].",
                    case1.calculateTotalDebt(), caseService.getCaseDebtStatusLabel(101),
                    case2.calculateTotalDebt(), caseService.getCaseDebtStatusLabel(102), exp1.getExpenseId()));

            // [FR-007] Dispositions, tasks & chronological schedule calendar
            caseService.addDeadline(101, "Audiencia de juicio", "Presentar testigos",
                    DeadlineType.HEARING, LocalDate.now().plusDays(20), "asistente@legalsync.ec");
            Deadline earlierTask = caseService.addDeadline(101, "Presentar escrito de prueba", "Adjuntar certificaciones",
                    DeadlineType.FILING, LocalDate.now().plusDays(5), "junior@legalsync.ec");
            caseService.completeDeadline(101, earlierTask.getDeadlineId());
            List<Deadline> schedule = caseService.getChronologicalSchedule();
            assertCondition(schedule.size() == 2, "Deben existir 2 diligencias en la agenda.");
            assertCondition(schedule.get(0).getTargetDate().isBefore(schedule.get(1).getTargetDate()),
                    "El calendario debe ordenarse cronológicamente por fecha ascendente.");
            System.out.println("[FR-007] Disposiciones, tareas completadas y calendario cronológico verificados.");

            // [FR-008] Attach document and evidence local file paths
            caseService.attachDocument(101, "Demanda_Alimentos.pdf", "PDF",
                    "C:\\expedientes\\101\\Demanda_Alimentos.pdf", LocalDate.of(2026, 10, 10));
            caseService.attachEvidence(101, "Certificado de ingresos y rol de pagos", "DOCUMENTAL",
                    "C:\\expedientes\\101\\evidencia_ingresos.pdf", LocalDate.of(2026, 10, 11));
            assertCondition(case1.getDocuments().size() == 1 && case1.getEvidences().size() == 1,
                    "Caso 101 debe contener 1 documento y 1 evidencia.");
            System.out.println("[FR-008] Vinculación de rutas locales de documentos y evidencias verificada.");

            // [FR-005] Multi-criteria SearchEngine
            assertCondition(search.searchByCaseId(caseService.getAllCases(), 101) != null, "Búsqueda por ID falló.");
            assertCondition(search.searchByClientName(caseService.getAllCases(), "Peña").size() == 1, "Búsqueda por cliente falló.");
            assertCondition(search.filterByCategory(caseService.getAllCases(), LegalCategory.FAMILY).size() == 1, "Filtro por categoría falló.");
            assertCondition(search.filterByStatus(caseService.getAllCases(), CaseStatus.PASSIVE).size() == 1, "Filtro por estado PASSIVE falló.");
            System.out.println("[FR-005] Motor de búsqueda multicriterio (ID, Cliente, Categoría, Estado) verificado.");

            // [RBAC: SECRETARY strictly read-only + blocked from audit log]
            auth.logout();
            User secretary = auth.login("secretaria@legalsync.ec", "admin123");
            assertCondition(secretary.getRole() == Role.SECRETARY, "Login de secretaria falló.");

            boolean secBlockedClient = expectUnauthorized(() ->
                    clientService.registerClient("1700000001", "Bloqueado", "0990000000", "b@b.ec", "Quito"));
            boolean secBlockedExpense = expectUnauthorized(() ->
                    caseService.addExpense(101, "No permitido", 10.0, LocalDate.now(), false));
            boolean secBlockedStatus = expectUnauthorized(() ->
                    caseService.updateCaseStatus(101, CaseStatus.CLOSED, null));
            boolean secBlockedUsers = expectUnauthorized(() ->
                    auth.assignUserRole("junior@legalsync.ec", Role.DIRECTOR));
            boolean secBlockedAudit = expectUnauthorized(() ->
                    auditService.getAuditLog(secretary));

            assertCondition(secBlockedClient && secBlockedExpense && secBlockedStatus
                    && secBlockedUsers && secBlockedAudit,
                    "SECRETARY debe quedar bloqueada en toda operación de escritura, roles y auditoría.");

            // SECRETARY CAN read schedule calendar and export CSV reports (BR-002 / FR-009.3)
            assertCondition(caseService.getChronologicalSchedule().size() == 2, "Secretaria debe poder consultar agenda.");
            List<Path> exportedReports = reportService.exportAllReports();
            assertCondition(exportedReports.size() == 2, "Secretaria debe poder exportar reportes CSV.");
            System.out.println("[RBAC + FR-009.3] Bloqueo total de escritura/auditoría para SECRETARY y exportación CSV verificados.");

            // [FR-009.2] PARTNER can read audit log, cannot manage users
            auth.logout();
            User partnerUser = auth.login("socia@legalsync.ec", "admin123");
            List<AuditEntry> auditHistory = auditService.getAuditLog(partnerUser);
            assertCondition(auditHistory.size() >= 10, "Auditoría debe registrar todas las operaciones ejecutadas.");
            boolean partnerBlockedUsers = expectUnauthorized(() ->
                    auth.setUserActiveStatus("secretaria@legalsync.ec", false));
            assertCondition(partnerBlockedUsers, "PARTNER no puede administrar cuentas de usuario (solo DIRECTOR).");
            System.out.println("[FR-009.1/009.2] Auditoría automática verificada (" + auditHistory.size() + " eventos registrados).");

            // Display active accounts table using ConsoleTableFormatter
            List<String[]> userRows = new ArrayList<>();
            for (User u : auth.getActiveUsers()) {
                userRows.add(new String[]{
                        String.valueOf(u.getUserId()),
                        u.getName(),
                        u.getEmail(),
                        u.getRole().getDisplayName(),
                        u.getPassword()
                });
            }
            ConsoleTableFormatter.printTable(
                    "CUENTAS ACTIVAS VERIFICADAS EN data/users.json",
                    new String[]{"ID", "Nombre", "Correo", "Rol", "Contraseña"},
                    userRows,
                    32
            );

            System.out.println("\n[OK] TODAS LAS VERIFICACIONES DE FASE 3 (FR-001..FR-009 Y RBAC) PASARON EXITOSAMENTE.");
        } catch (Exception | AssertionError e) {
            System.err.println("\n[ERROR DE VERIFICACIÓN] " + e.getMessage());
            e.printStackTrace(System.err);
            System.exit(1);
        }
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws LegalSyncException;
    }

    private static boolean expectUnauthorized(ThrowingAction action) {
        try {
            action.run();
            return false;
        } catch (UnauthorizedActionException expected) {
            return true;
        } catch (LegalSyncException unexpected) {
            return false;
        }
    }

    private static void assertCondition(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
