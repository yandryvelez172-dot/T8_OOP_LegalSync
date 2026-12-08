package ec.edu.espe.legalsync.view;

import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.PersistenceException;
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
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.service.LegalSyncService;
import ec.edu.espe.legalsync.utils.ConsoleInputValidator;
import ec.edu.espe.legalsync.utils.ConsoleTableFormatter;
import ec.edu.espe.legalsync.utils.CsvReportGenerator;
import ec.edu.espe.legalsync.utils.MongoConnectionManager;
import ec.edu.espe.legalsync.utils.MongoFileManager;
import java.io.Console;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

/**
 * Interactive Spanish console user interface for LegalSync (v2.0) covering
 * FR-001 through FR-009, INT-001, NFR-001, and NFR-005.
 * Uses polymorphic {@link Permissible} permissions for role-adapted navigation.
 *
 * @author CodeLex Team, ESPE
 */
public class LegalSyncSystem {

    private static final String[] MENU_LABELS = {
        "1. Gestión de usuarios y roles por correo (Solo Director)",
        "2. Seguridad de cuenta y cambio de contraseña",
        "3. Registro y actualización de clientes y demandados",
        "4. Registro, codificación y estado de expedientes judiciales",
        "5. Buscador multicriterio de casos, clientes y deudas",
        "6. Libro de gastos legales y control de deudas por caso",
        "7. Disposiciones, tareas pendientes y calendario cronológico",
        "8. Vinculación de rutas locales de documentos y evidencias",
        "9. Generación de reportes CSV y consulta de auditoría",
        "0. Cerrar sesión (volver a la pantalla de inicio de sesión)"
    };

    private static final Scanner SCANNER = new Scanner(System.in, StandardCharsets.UTF_8);
    private static Path baseDirectory = Path.of("");
    private static LegalSyncService service;
    private static MongoFileManager activeMongoStorage;
    private static String activeStorageLabel = "data/users.json";

    public static void main(String[] args) {
        configureUtf8Console();
        baseDirectory = (args != null && args.length > 0) ? Path.of(args[0]) : Path.of("");
        printApplicationBanner();
        initializeHybridStorage();

        boolean running = true;
        while (running) {
            if (service.getCurrentUser() == null) {
                running = showLoginScreen();
            } else {
                showMainMenu();
            }
        }
        closeActiveCloudStorage();
        System.out.println("\nGracias por utilizar LegalSync. Todos los datos se encuentran sincronizados.");
    }

    private static void initializeHybridStorage() {
        if (MongoConnectionManager.isConfigured(baseDirectory)) {
            MongoFileManager mongoStorage = null;
            try {
                mongoStorage = new MongoFileManager(baseDirectory);
                CsvReportGenerator csvExporter = new CsvReportGenerator(mongoStorage.getReportsDirectory());
                service = new LegalSyncService(mongoStorage, csvExporter);
                activeMongoStorage = mongoStorage;
                activeStorageLabel = "MongoDB Atlas (" + mongoStorage.getConnectionManager().getDatabaseName() + ")";
                Runtime.getRuntime().addShutdownHook(new Thread(LegalSyncSystem::closeActiveCloudStorage));
                System.out.println("[NUBE] Conectado a MongoDB Atlas (10 colecciones activas) | BD: "
                        + mongoStorage.getConnectionManager().getDatabaseName());
                return;
            } catch (PersistenceException e) {
                if (mongoStorage != null) {
                    mongoStorage.close();
                }
                System.out.println("[AVISO NUBE] No se pudo conectar a MongoDB Atlas: " + e.getMessage());
                System.out.println("[LOCAL] Activando respaldo automático en archivos JSON locales.");
            }
        } else {
            System.out.println("[LOCAL] Modo offline activo (archivos JSON locales).");
        }
        service = new LegalSyncService(baseDirectory);
        activeStorageLabel = "data/users.json";
    }

    private static void closeActiveCloudStorage() {
        if (activeMongoStorage != null) {
            activeMongoStorage.close();
            activeMongoStorage = null;
        }
    }

    private static void configureUtf8Console() {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));
    }

    private static void printApplicationBanner() {
        System.out.println("==========================================================================");
        System.out.println("           LEGALSYNC - SISTEMA DE GESTIÓN DE CASOS LEGALES (v2.0)         ");
        System.out.println("               Equipo CodeLex | ESPE - Programación Orientada a Objetos   ");
        System.out.println("==========================================================================");
    }

    // --- FR-002: Authentication Screen ---

    private static boolean showLoginScreen() {
        System.out.println("\n================ INICIO DE SESIÓN (" + activeStorageLabel + ") ================");
        displayActiveLoginCredentials();
        System.out.println("Escriba 'SALIR' en el correo para cerrar el programa.");

        String email = ConsoleInputValidator.readRequiredText(SCANNER, "Correo electrónico registrado: ");
        if ("SALIR".equalsIgnoreCase(email) || "EXIT".equalsIgnoreCase(email)) {
            return false;
        }

        String password = readPasswordInput("Contraseña: ");
        try {
            User loggedUser = service.authenticate(email, password);
            System.out.println("\n[BIENVENIDO] Sesión iniciada como: " + loggedUser.getName()
                    + " | Rol: " + loggedUser.getRole().getDisplayName());
            System.out.println("Permisos: " + loggedUser.getRoleCapabilitiesSummary());
        } catch (LegalSyncException e) {
            System.out.println("\n[ERROR DE AUTENTICACIÓN - " + e.getErrorCode() + "] " + e.getMessage());
        }
        return true;
    }

    private static void displayActiveLoginCredentials() {
        List<User> activeUsers = service.getActiveUsers();
        List<String[]> rows = new ArrayList<>();
        for (User u : activeUsers) {
            rows.add(new String[]{
                    u.getEmail(),
                    u.getName(),
                    u.getRole().getDisplayName()
            });
        }
        ConsoleTableFormatter.printTable(
                "CUENTAS ACTIVAS DISPONIBLES (" + activeStorageLabel + ")",
                new String[]{"Correo Electrónico", "Nombre Completo", "Rol"},
                rows,
                36
        );
    }

    private static String readPasswordInput(String prompt) {
        Console console = System.console();
        if (console != null && console.isTerminal()) {
            char[] passwordChars = console.readPassword("%s", prompt);
            return (passwordChars != null) ? new String(passwordChars).trim() : "";
        }
        System.out.print(prompt);
        return SCANNER.nextLine().trim();
    }

    // --- Dynamic Role-Aware Main Console Menu ---

    private static void showMainMenu() {
        User current = service.getCurrentUser();
        List<Integer> allowedOptions = current.getAllowedMenuOptions();

        System.out.println("\n==========================================================================");
        System.out.println(" MENÚ PRINCIPAL | Usuario: " + current.getName()
                + " (" + current.getEmail() + ") | Rol: " + current.getRole().getDisplayName());
        System.out.println(" Alcance: " + current.getRoleCapabilitiesSummary());
        System.out.println("==========================================================================");

        for (int i = 0; i < MENU_LABELS.length; i++) {
            int optionNumber = (i == 9) ? 0 : (i + 1);
            String tag = buildAccessTag(current, allowedOptions, optionNumber);
            System.out.println("  " + MENU_LABELS[i] + tag);
        }
        System.out.println("==========================================================================");

        int option = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione una opción (0-9): ", 0, 9);
        try {
            switch (option) {
                case 1 -> handleOperation1Users();
                case 2 -> handleOperation2ChangePassword();
                case 3 -> handleOperation3ClientsAndDefendants();
                case 4 -> handleOperation4CaseFiles();
                case 5 -> handleOperation5SearchEngine();
                case 6 -> handleOperation6ExpensesAndDebt();
                case 7 -> handleOperation7DispositionsAndCalendar();
                case 8 -> handleOperation8DocumentsAndEvidences();
                case 9 -> handleOperation9ReportsAndAudit();
                case 0 -> {
                    service.logout();
                    System.out.println("\n[SESIÓN CERRADA] Ha regresado a la pantalla de inicio de sesión.");
                }
                default -> System.out.println("[AVISO] Opción no reconocida.");
            }
        } catch (LegalSyncException e) {
            System.out.println("\n[OPERACIÓN RECHAZADA - " + e.getErrorCode() + "] " + e.getMessage());
        } catch (Exception e) {
            System.out.println("\n[ERROR INESPERADO] Ocurrió un inconveniente: " + e.getMessage());
        }
    }

    private static String buildAccessTag(User user, List<Integer> allowedOptions, int optionNumber) {
        if (optionNumber == 0 || optionNumber == 2) {
            return "";
        }
        if (!allowedOptions.contains(optionNumber)) {
            return " [RESTRINGIDO]";
        }
        if (user.getRole() == Role.SECRETARY && (optionNumber == 6 || optionNumber == 7 || optionNumber == 8)) {
            return " [SOLO LECTURA]";
        }
        return "";
    }

    // --- OP 1 (FR-001): User & Role Management ---

    private static void handleOperation1Users() throws LegalSyncException {
        System.out.println("\n--- OPCIÓN 1: GESTIÓN DE USUARIOS Y ROLES (data/users.json) ---");
        System.out.println("  1. Listar todos los usuarios registrados");
        System.out.println("  2. Crear usuario o actualizar cuenta por correo (Solo Director)");
        System.out.println("  3. Cambiar el rol de un usuario existente (Solo Director)");
        System.out.println("  4. Habilitar o deshabilitar una cuenta (Solo Director)");
        System.out.println("  0. Volver al menú principal");

        int sub = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione una acción: ", 0, 4);
        switch (sub) {
            case 1 -> printUsersTable(service.getUsers());
            case 2 -> {
                service.verifyDirectorPermission();
                String email = ConsoleInputValidator.readValidEmail(SCANNER, "Correo electrónico institucional: ");
                String name = ConsoleInputValidator.readRequiredText(SCANNER, "Nombre completo: ");
                String password = ConsoleInputValidator.readRequiredText(SCANNER, "Contraseña: ");
                Role role = selectRole();
                String extraLabel = resolveExtraDetailPrompt(role);
                String extra = ConsoleInputValidator.readOptionalText(SCANNER, extraLabel);
                boolean active = ConsoleInputValidator.readYesNo(SCANNER, "¿Habilitar acceso inmediato? (s/n): ");

                User saved = service.getAuthenticationService()
                        .registerOrUpdateUser(name, email, password, role, active, extra);
                System.out.println("[ÉXITO] Cuenta guardada en data/users.json: " + saved.getDetails());
            }
            case 3 -> {
                service.verifyDirectorPermission();
                printUsersTable(service.getUsers());
                String email = ConsoleInputValidator.readValidEmail(SCANNER, "Correo del usuario a modificar: ");
                Role newRole = selectRole();
                User updated = service.getAuthenticationService().assignUserRole(email, newRole);
                System.out.println("[ÉXITO] Rol actualizado para " + updated.getEmail()
                        + " -> " + updated.getRole().getDisplayName());
            }
            case 4 -> {
                service.verifyDirectorPermission();
                printUsersTable(service.getUsers());
                String email = ConsoleInputValidator.readValidEmail(SCANNER, "Correo del usuario: ");
                boolean enable = ConsoleInputValidator.readYesNo(SCANNER, "¿Activar la cuenta? (s = Activar / n = Desactivar): ");
                service.getAuthenticationService().setUserActiveStatus(email, enable);
                System.out.println("[ÉXITO] Estado de cuenta actualizado en data/users.json.");
            }
            default -> {
                // Return to main menu
            }
        }
    }

    private static String resolveExtraDetailPrompt(Role role) {
        if (role == Role.LEGAL_ASSISTANT) {
            return "Unidad Judicial asignada (opcional): ";
        }
        if (role == Role.SECRETARY) {
            return "Área de oficina (opcional): ";
        }
        return "Número de matrícula profesional (opcional): ";
    }

    // --- OP 2 (FR-002): Account Security & Password Change ---

    private static void handleOperation2ChangePassword() throws LegalSyncException {
        User current = service.getCurrentUser();
        System.out.println("\n--- OPCIÓN 2: SEGURIDAD DE CUENTA Y CONTRASEÑA ---");
        System.out.println("Perfil actual: " + current.getDetails());

        if (ConsoleInputValidator.readYesNo(SCANNER, "¿Desea cambiar su contraseña actual? (s/n): ")) {
            String currentPass = readPasswordInput("Contraseña actual: ");
            String newPass = readPasswordInput("Nueva contraseña (mínimo 4 caracteres): ");
            String confirmPass = readPasswordInput("Confirme la nueva contraseña: ");
            if (!newPass.equals(confirmPass)) {
                System.out.println("[AVISO] Las contraseñas nuevas no coinciden. Operación cancelada.");
                return;
            }
            service.changeCurrentUserPassword(currentPass, newPass);
            System.out.println("[ÉXITO] Su contraseña ha sido actualizada en data/users.json.");
        }
    }

    // --- OP 3 (FR-003): Clients & Defendants ---

    private static void handleOperation3ClientsAndDefendants() throws LegalSyncException {
        System.out.println("\n--- OPCIÓN 3: CLIENTES Y DEMANDADOS (data/clients.json) ---");
        System.out.println("  1. Listar clientes registrados");
        System.out.println("  2. Registrar nuevo cliente");
        System.out.println("  3. Actualizar datos de un cliente");
        System.out.println("  4. Actualizar datos del demandado en un expediente");
        System.out.println("  0. Volver al menú principal");

        int sub = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione una acción: ", 0, 4);
        switch (sub) {
            case 1 -> printClientsTable(service.getClients());
            case 2 -> {
                service.verifyWritePermission();
                String idNumber = ConsoleInputValidator.readRequiredText(SCANNER, "Cédula o RUC del cliente: ");
                String name = ConsoleInputValidator.readRequiredText(SCANNER, "Nombre completo o razón social: ");
                String phone = ConsoleInputValidator.readRequiredText(SCANNER, "Teléfono de contacto: ");
                String email = ConsoleInputValidator.readValidEmail(SCANNER, "Correo electrónico: ");
                String address = ConsoleInputValidator.readRequiredText(SCANNER, "Dirección domiciliaria: ");

                Client created = service.registerClient(idNumber, name, phone, email, address);
                System.out.println("[ÉXITO] Cliente registrado con ID #" + created.getClientId() + " en data/clients.json.");
            }
            case 3 -> {
                service.verifyWritePermission();
                printClientsTable(service.getClients());
                if (service.getClients().isEmpty()) {
                    return;
                }
                int clientId = ConsoleInputValidator.readPositiveInt(SCANNER, "ID del cliente a actualizar: ");
                System.out.println("(Deje un campo en blanco para mantener el valor actual)");
                String name = ConsoleInputValidator.readOptionalText(SCANNER, "Nuevo nombre: ");
                String phone = ConsoleInputValidator.readOptionalText(SCANNER, "Nuevo teléfono: ");
                String email = ConsoleInputValidator.readOptionalText(SCANNER, "Nuevo correo electrónico: ");
                String address = ConsoleInputValidator.readOptionalText(SCANNER, "Nueva dirección: ");

                Client updated = service.updateClient(clientId, name, phone, email, address);
                System.out.println("[ÉXITO] Cliente actualizado: " + updated.getDetails());
            }
            case 4 -> {
                service.verifyWritePermission();
                printCasesTable(service.getCaseFiles(), "EXPEDIENTES DISPONIBLES");
                if (service.getCaseFiles().isEmpty()) {
                    return;
                }
                int caseId = ConsoleInputValidator.readPositiveInt(SCANNER, "ID del caso cuyo demandado desea actualizar: ");
                System.out.println("(Deje un campo en blanco para mantener el valor actual)");
                String defName = ConsoleInputValidator.readOptionalText(SCANNER, "Nuevo nombre del demandado: ");
                String contact = ConsoleInputValidator.readOptionalText(SCANNER, "Nuevo contacto del demandado: ");
                String address = ConsoleInputValidator.readOptionalText(SCANNER, "Nueva dirección del demandado: ");

                service.getCaseService().updateCaseDefendant(caseId, defName, contact, address);
                System.out.println("[ÉXITO] Datos del demandado actualizados en data/cases.json.");
            }
            default -> {
                // Return to main menu
            }
        }
    }

    // --- OP 4 (FR-004): Case Registration & Status Management ---

    private static void handleOperation4CaseFiles() throws LegalSyncException {
        System.out.println("\n--- OPCIÓN 4: EXPEDIENTES JUDICIALES (data/cases.json) ---");
        System.out.println("  1. Listar todos los expedientes");
        System.out.println("  2. Registrar y clasificar nuevo expediente");
        System.out.println("  3. Actualizar estado (Activo/Pasivo/Cerrado) y prioridad");
        System.out.println("  0. Volver al menú principal");

        int sub = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione una acción: ", 0, 3);
        switch (sub) {
            case 1 -> printCasesTable(service.getCaseFiles(), "LISTADO GENERAL DE EXPEDIENTES");
            case 2 -> registerNewCaseFlow();
            case 3 -> {
                service.verifyWritePermission();
                printCasesTable(service.getCaseFiles(), "EXPEDIENTES REGISTRADOS");
                if (service.getCaseFiles().isEmpty()) {
                    return;
                }
                int caseId = ConsoleInputValidator.readPositiveInt(SCANNER, "ID del caso a actualizar: ");
                CaseStatus newStatus = selectCaseStatus();
                Priority newPriority = selectPriority();
                CaseFile updated = service.getCaseService().updateCaseStatus(caseId, newStatus, newPriority);
                System.out.println("[ÉXITO] Caso #" + updated.getCaseId() + " actualizado -> Estado: "
                        + updated.getStatus().getDisplayName() + " | Prioridad: " + updated.getPriority().getDisplayName());
            }
            default -> {
                // Return to main menu
            }
        }
    }

    private static void registerNewCaseFlow() throws LegalSyncException {
        service.verifyWritePermission();
        if (service.getClients().isEmpty()) {
            System.out.println("[AVISO] No hay clientes registrados. Primero registre un cliente en la Opción 3.");
            return;
        }

        int suggestedId = service.getCaseService().generateNextCaseId();
        System.out.println("ID sugerido para el nuevo caso: " + suggestedId);
        int caseId = ConsoleInputValidator.readPositiveInt(SCANNER, "Ingrese ID único del caso: ");
        String docket = ConsoleInputValidator.readRequiredText(SCANNER, "Codificación oficial de juicio (ej. 17203-2026-00890): ");
        String title = ConsoleInputValidator.readRequiredText(SCANNER, "Título del expediente: ");
        String processClass = ConsoleInputValidator.readRequiredText(SCANNER, "Clase de proceso (ej. Ordinario, Sumario, Ejecutivo): ");
        LegalCategory category = selectLegalCategory();
        Priority priority = selectPriority();
        String judicialUnit = ConsoleInputValidator.readRequiredText(SCANNER, "Unidad Judicial: ");
        CaseStatus status = selectCaseStatus();
        LocalDate openingDate = ConsoleInputValidator.readDate(SCANNER, "Fecha de apertura (AAAA-MM-DD): ");

        printClientsTable(service.getClients());
        int clientId = ConsoleInputValidator.readPositiveInt(SCANNER, "Seleccione el ID del cliente: ");
        Client client = service.findClientById(clientId);
        if (client == null) {
            System.out.println("[AVISO] No existe un cliente con ID #" + clientId + ".");
            return;
        }

        System.out.println("\nDatos de la contraparte (Demandado):");
        String defIdNumber = ConsoleInputValidator.readRequiredText(SCANNER, "Cédula o RUC del demandado: ");
        String defName = ConsoleInputValidator.readRequiredText(SCANNER, "Nombre completo del demandado: ");
        String defContact = ConsoleInputValidator.readOptionalText(SCANNER, "Teléfono o contacto del demandado: ");
        String defAddress = ConsoleInputValidator.readOptionalText(SCANNER, "Dirección del demandado: ");
        Defendant defendant = service.getClientService()
                .createValidatedDefendant(caseId, defIdNumber, defName, defContact, defAddress);

        Lawyer assignedLawyer = selectAssignedLawyer();
        CaseFile created = service.getCaseService().registerCaseFile(
                caseId, docket, title, processClass, category, priority,
                judicialUnit, status, openingDate, client, defendant, assignedLawyer
        );
        System.out.println("[ÉXITO] Expediente #" + created.getCaseId() + " (" + created.getDocketNumber()
                + ") guardado en data/cases.json.");
    }

    private static Lawyer selectAssignedLawyer() {
        List<Lawyer> lawyers = service.getAuthenticationService().getLawyers();
        if (!lawyers.isEmpty()) {
            List<String[]> rows = new ArrayList<>();
            for (int i = 0; i < lawyers.size(); i++) {
                Lawyer l = lawyers.get(i);
                rows.add(new String[]{
                        String.valueOf(i + 1),
                        l.getName(),
                        l.getEmail(),
                        l.getRole().getDisplayName(),
                        l.getLicenseNumber()
                });
            }
            ConsoleTableFormatter.printTable(
                    "ABOGADOS DISPONIBLES PARA ASIGNACIÓN",
                    new String[]{"#", "Nombre", "Correo", "Rol", "Matrícula"},
                    rows,
                    30
            );
            int choice = ConsoleInputValidator.readIntInRange(SCANNER,
                    "Seleccione el número del abogado asignado (1-" + lawyers.size() + "): ", 1, lawyers.size());
            return lawyers.get(choice - 1);
        }
        String lawName = ConsoleInputValidator.readRequiredText(SCANNER, "Nombre del abogado asignado: ");
        String lawEmail = ConsoleInputValidator.readValidEmail(SCANNER, "Correo del abogado asignado: ");
        String license = ConsoleInputValidator.readOptionalText(SCANNER, "Matrícula profesional: ");
        return new Lawyer(1, lawName, lawEmail, "ASSOCIATE_LAWYER", license);
    }

    // --- OP 5 (FR-005): Multi-Criteria Search & Client Debt View ---

    private static void handleOperation5SearchEngine() {
        System.out.println("\n--- OPCIÓN 5: BUSCADOR MULTICRITERIO DE CASOS Y DEUDAS ---");
        System.out.println("  1. Buscar por ID de caso (ficha completa, perfil del cliente y deuda)");
        System.out.println("  2. Buscar por nombre del cliente");
        System.out.println("  3. Filtrar por categoría legal");
        System.out.println("  4. Filtrar por estado del caso (Activo / Pasivo / otros)");
        System.out.println("  5. Búsqueda combinada multicriterio");
        System.out.println("  6. Ver todos los expedientes");
        System.out.println("  0. Volver al menú principal");

        int sub = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione criterio de búsqueda: ", 0, 6);
        List<CaseFile> allCases = service.getCaseFiles();

        switch (sub) {
            case 1 -> {
                int id = ConsoleInputValidator.readPositiveInt(SCANNER, "Ingrese ID de caso: ");
                CaseFile found = service.findCaseById(id);
                if (found == null) {
                    System.out.println("[INFO] No se encontró ningún expediente con ID #" + id + ".");
                } else {
                    displayFullCaseDossier(found);
                }
            }
            case 2 -> {
                String query = ConsoleInputValidator.readRequiredText(SCANNER, "Nombre o parte del nombre del cliente: ");
                List<CaseFile> results = service.searchByClientName(query);
                showSearchResultsWithInspection(results, "RESULTADOS POR CLIENTE: " + query);
            }
            case 3 -> {
                LegalCategory cat = selectLegalCategory();
                List<CaseFile> results = service.getSearchEngine().filterByCategory(allCases, cat);
                showSearchResultsWithInspection(results, "CASOS EN CATEGORÍA: " + cat.getDisplayName());
            }
            case 4 -> {
                CaseStatus status = selectCaseStatus();
                List<CaseFile> results = service.getSearchEngine().filterByStatus(allCases, status);
                showSearchResultsWithInspection(results, "CASOS EN ESTADO: " + status.getDisplayName());
            }
            case 5 -> {
                String clientQuery = ConsoleInputValidator.readOptionalText(SCANNER,
                        "Nombre de cliente (deje vacío para omitir): ");
                LegalCategory cat = ConsoleInputValidator.readYesNo(SCANNER, "¿Filtrar por categoría legal? (s/n): ")
                        ? selectLegalCategory() : null;
                CaseStatus status = ConsoleInputValidator.readYesNo(SCANNER, "¿Filtrar por estado del caso? (s/n): ")
                        ? selectCaseStatus() : null;
                List<CaseFile> results = service.getSearchEngine()
                        .searchMultiCriteria(allCases, null, clientQuery, cat, status);
                showSearchResultsWithInspection(results, "RESULTADOS DE BÚSQUEDA COMBINADA");
            }
            case 6 -> showSearchResultsWithInspection(allCases, "TODOS LOS EXPEDIENTES REGISTRADOS");
            default -> {
                // Return to main menu
            }
        }
    }

    private static void showSearchResultsWithInspection(List<CaseFile> results, String title) {
        printCasesTable(results, title);
        if (!results.isEmpty()
                && ConsoleInputValidator.readYesNo(SCANNER, "¿Desea abrir la ficha completa y estado de deuda de un caso? (s/n): ")) {
            int caseId = ConsoleInputValidator.readPositiveInt(SCANNER, "Ingrese el ID del caso a inspeccionar: ");
            CaseFile selected = service.findCaseById(caseId);
            if (selected != null) {
                displayFullCaseDossier(selected);
            } else {
                System.out.println("[INFO] No se encontró un caso con ID #" + caseId + ".");
            }
        }
    }

    private static void displayFullCaseDossier(CaseFile cf) {
        System.out.println("\n==========================================================================");
        System.out.println(" FICHA COMPLETA DEL EXPEDIENTE #" + cf.getCaseId() + " | JUICIO: " + cf.getDocketNumber());
        System.out.println("==========================================================================");
        System.out.println(" Título          : " + cf.getTitle());
        System.out.println(" Clase proceso   : " + cf.getProcessClass()
                + " | Categoría: " + cf.getCategory().getDisplayName()
                + " | Prioridad: " + cf.getPriority().getDisplayName());
        System.out.println(" Unidad Judicial : " + cf.getJudicialUnit()
                + " | Estado: " + cf.getStatus().getDisplayName()
                + " | Apertura: " + cf.getOpeningDate());
        List<Lawyer> assignedLawyers = cf.getAssignedLawyers();
        if (!assignedLawyers.isEmpty()) {
            StringBuilder lawyersText = new StringBuilder();
            for (int i = 0; i < assignedLawyers.size(); i++) {
                Lawyer law = assignedLawyers.get(i);
                if (i > 0) {
                    lawyersText.append(", ");
                }
                lawyersText.append(law.getName()).append(" (").append(law.getEmail()).append(")");
            }
            System.out.println(" Abogados        : " + lawyersText);
        }
        if (cf.getClient() != null) {
            System.out.println(" CLIENTE         : " + cf.getClient().getDetails());
        }
        if (cf.getDefendant() != null) {
            System.out.println(" DEMANDADO       : " + cf.getDefendant().getDetails());
        }

        printCaseExpensesStatement(cf);

        if (!cf.getDocuments().isEmpty()) {
            List<String[]> docRows = new ArrayList<>();
            for (Document d : cf.getDocuments()) {
                docRows.add(new String[]{
                        String.valueOf(d.getDocumentId()), d.getName(), d.getType(),
                        String.valueOf(d.getUploadDate()), d.getFilePath()
                });
            }
            ConsoleTableFormatter.printTable("DOCUMENTOS VINCULADOS",
                    new String[]{"ID", "Nombre", "Tipo", "Fecha", "Ruta Local"}, docRows, 40);
        }

        if (!cf.getEvidences().isEmpty()) {
            List<String[]> evRows = new ArrayList<>();
            for (Evidence ev : cf.getEvidences()) {
                evRows.add(new String[]{
                        String.valueOf(ev.getEvidenceId()), ev.getType(), ev.getDescription(),
                        String.valueOf(ev.getCollectionDate()), ev.getFilePath()
                });
            }
            ConsoleTableFormatter.printTable("EVIDENCIAS VINCULADAS",
                    new String[]{"ID", "Tipo", "Descripción", "Recolección", "Ruta Local"}, evRows, 40);
        }
    }

    // --- OP 6 (FR-006): Case Expenses & Client Debt Ledger ---

    private static void handleOperation6ExpensesAndDebt() throws LegalSyncException {
        System.out.println("\n--- OPCIÓN 6: LIBRO DE GASTOS LEGALES Y DEUDAS ---");
        System.out.println("  1. Consultar estado de cuenta y gastos de un caso");
        System.out.println("  2. Registrar nuevo gasto procesal en un caso");
        System.out.println("  3. Marcar un gasto pendiente como PAGADO");
        System.out.println("  0. Volver al menú principal");

        int sub = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione una acción: ", 0, 3);
        if (sub == 0) {
            return;
        }

        printCasesTable(service.getCaseFiles(), "EXPEDIENTES DISPONIBLES");
        if (service.getCaseFiles().isEmpty()) {
            return;
        }
        int caseId = ConsoleInputValidator.readPositiveInt(SCANNER, "Ingrese el ID del caso: ");

        switch (sub) {
            case 1 -> {
                CaseFile cf = service.getCaseService().requireCaseById(caseId);
                printCaseExpensesStatement(cf);
            }
            case 2 -> {
                service.verifyWritePermission();
                String description = ConsoleInputValidator.readRequiredText(SCANNER,
                        "Descripción del gasto (ej. Copias certificadas para demanda): ");
                double amount = ConsoleInputValidator.readPositiveDouble(SCANNER, "Monto en USD (ej. 5.00): ");
                LocalDate date = ConsoleInputValidator.readDate(SCANNER, "Fecha del gasto (AAAA-MM-DD): ");
                boolean paid = ConsoleInputValidator.readYesNo(SCANNER, "¿El gasto ya se encuentra pagado? (s/n): ");

                Expense added = service.getCaseService().addExpense(caseId, description, amount, date, paid);
                CaseFile updated = service.getCaseService().requireCaseById(caseId);
                System.out.println("[ÉXITO] Gasto #" + added.getExpenseId() + " registrado en data/cases.json.");
                printCaseExpensesStatement(updated);
            }
            case 3 -> {
                service.verifyWritePermission();
                CaseFile cf = service.getCaseService().requireCaseById(caseId);
                printCaseExpensesStatement(cf);
                if (cf.getExpenses().isEmpty()) {
                    return;
                }
                int expenseId = ConsoleInputValidator.readPositiveInt(SCANNER, "ID del gasto a marcar como PAGADO: ");
                service.markExpenseAsPaid(caseId, expenseId);
                System.out.println("[ÉXITO] Gasto #" + expenseId + " marcado como PAGADO.");
                printCaseExpensesStatement(cf);
            }
            default -> {
                // Return to main menu
            }
        }
    }

    private static void printCaseExpensesStatement(CaseFile cf) {
        List<String[]> rows = new ArrayList<>();
        for (Expense ex : cf.getExpenses()) {
            rows.add(new String[]{
                    String.valueOf(ex.getExpenseId()),
                    String.valueOf(ex.getExpenseDate()),
                    ex.getDescription(),
                    String.format(Locale.US, "$%.2f", ex.getAmount()),
                    ex.isPaid() ? "PAGADO" : "PENDIENTE"
            });
        }
        ConsoleTableFormatter.printTable(
                "ESTADO DE GASTOS — CASO #" + cf.getCaseId() + " (" + cf.getDocketNumber() + ")",
                new String[]{"ID", "Fecha", "Descripción", "Monto", "Estado"},
                rows,
                40
        );
        String accountLabel = cf.isPaidInFull() ? "PAGADO EN SU TOTALIDAD" : "PENDIENTE";
        System.out.printf(Locale.US,
                "  RESUMEN FINANCIERO -> Total Facturado: $%.2f | Total Pagado: $%.2f | Deuda Pendiente: $%.2f | Estado: %s%n",
                cf.calculateTotalBilled(), cf.calculateTotalPaid(), cf.calculateTotalDebt(), accountLabel);
    }

    // --- OP 7 (FR-007): Dispositions, Pending Tasks & Chronological Calendar ---

    private static void handleOperation7DispositionsAndCalendar() throws LegalSyncException {
        System.out.println("\n--- OPCIÓN 7: DISPOSICIONES, TAREAS Y CALENDARIO CRONOLÓGICO ---");
        System.out.println("  1. Consultar calendario cronológico de audiencias y tareas (con días restantes)");
        System.out.println("  2. Registrar nueva disposición / audiencia / tarea (Abogados)");
        System.out.println("  3. Modificar una tarea pendiente");
        System.out.println("  4. Marcar una tarea o diligencia como COMPLETADA");
        System.out.println("  0. Volver al menú principal");

        int sub = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione una acción: ", 0, 4);
        switch (sub) {
            case 1 -> printScheduleTable(service.getAllScheduleDeadlines());
            case 2 -> {
                service.getAuthenticationService().requirePermission(
                        Permissible.PERMISSION_ISSUE_DISPOSITIONS,
                        "Acceso denegado: solo los abogados pueden registrar nuevas disposiciones procesales."
                );
                printCasesTable(service.getCaseFiles(), "EXPEDIENTES DISPONIBLES");
                if (service.getCaseFiles().isEmpty()) {
                    return;
                }
                int caseId = ConsoleInputValidator.readPositiveInt(SCANNER, "ID del caso: ");
                String description = ConsoleInputValidator.readRequiredText(SCANNER, "Título de la audiencia o tarea: ");
                String disposition = ConsoleInputValidator.readRequiredText(SCANNER, "Disposición o instrucciones del abogado: ");
                DeadlineType type = selectDeadlineType();
                LocalDate targetDate = ConsoleInputValidator.readDate(SCANNER, "Fecha objetivo (AAAA-MM-DD): ");
                String assignedUser = ConsoleInputValidator.readRequiredText(SCANNER,
                        "Responsable (correo de Abogado Junior o Asistente / Unidad Judicial): ");

                Deadline created = service.getCaseService()
                        .addDeadline(caseId, description, disposition, type, targetDate, assignedUser);
                System.out.println("[ÉXITO] Diligencia #" + created.getDeadlineId()
                        + " agregada al calendario (faltan " + created.calculateRemainingDays() + " días).");
            }
            case 3 -> {
                service.verifyWritePermission();
                printScheduleTable(service.getAllScheduleDeadlines());
                if (service.getAllScheduleDeadlines().isEmpty()) {
                    return;
                }
                int caseId = ConsoleInputValidator.readPositiveInt(SCANNER, "ID del caso: ");
                int deadlineId = ConsoleInputValidator.readPositiveInt(SCANNER, "ID de la tarea a modificar: ");
                System.out.println("(Deje un campo en blanco para conservar su valor actual)");
                String newDesc = ConsoleInputValidator.readOptionalText(SCANNER, "Nueva descripción: ");
                String newDisp = ConsoleInputValidator.readOptionalText(SCANNER, "Nueva disposición: ");
                String rawDate = ConsoleInputValidator.readOptionalText(SCANNER, "Nueva fecha objetivo (AAAA-MM-DD): ");
                LocalDate newDate = rawDate.isEmpty() ? null : ConsoleInputValidator.parseDateStrict(rawDate);
                String newAssigned = ConsoleInputValidator.readOptionalText(SCANNER, "Nuevo responsable asignado: ");

                service.getCaseService().updateDeadline(caseId, deadlineId, newDesc, newDisp, newDate, newAssigned);
                System.out.println("[ÉXITO] Tarea #" + deadlineId + " actualizada en data/cases.json.");
            }
            case 4 -> {
                service.verifyWritePermission();
                printScheduleTable(service.getAllScheduleDeadlines());
                if (service.getAllScheduleDeadlines().isEmpty()) {
                    return;
                }
                int caseId = ConsoleInputValidator.readPositiveInt(SCANNER, "ID del caso: ");
                int deadlineId = ConsoleInputValidator.readPositiveInt(SCANNER, "ID de la tarea a marcar como COMPLETADA: ");
                service.completeDeadlineTask(caseId, deadlineId);
                System.out.println("[ÉXITO] Tarea #" + deadlineId + " marcada como COMPLETADA.");
            }
            default -> {
                // Return to main menu
            }
        }
    }

    // --- OP 8 (FR-008): Document & Evidence Local File Paths ---

    private static void handleOperation8DocumentsAndEvidences() throws LegalSyncException {
        System.out.println("\n--- OPCIÓN 8: DOCUMENTOS Y EVIDENCIAS (RUTAS LOCALES) ---");
        System.out.println("  1. Ver documentos y evidencias vinculados a un caso");
        System.out.println("  2. Vincular ruta local de documento a un caso");
        System.out.println("  3. Vincular ruta local de evidencia a un caso");
        System.out.println("  0. Volver al menú principal");

        int sub = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione una acción: ", 0, 3);
        if (sub == 0) {
            return;
        }
        printCasesTable(service.getCaseFiles(), "EXPEDIENTES DISPONIBLES");
        if (service.getCaseFiles().isEmpty()) {
            return;
        }
        int caseId = ConsoleInputValidator.readPositiveInt(SCANNER, "ID del caso: ");
        CaseFile cf = service.getCaseService().requireCaseById(caseId);

        switch (sub) {
            case 1 -> {
                List<String[]> docRows = new ArrayList<>();
                for (Document d : cf.getDocuments()) {
                    docRows.add(new String[]{
                            String.valueOf(d.getDocumentId()), d.getName(), d.getType(),
                            String.valueOf(d.getUploadDate()), d.getFilePath()
                    });
                }
                ConsoleTableFormatter.printTable("DOCUMENTOS DEL CASO #" + caseId,
                        new String[]{"ID", "Nombre", "Tipo", "Fecha", "Ruta Local"}, docRows, 40);

                List<String[]> evRows = new ArrayList<>();
                for (Evidence e : cf.getEvidences()) {
                    evRows.add(new String[]{
                            String.valueOf(e.getEvidenceId()), e.getType(), e.getDescription(),
                            String.valueOf(e.getCollectionDate()), e.getFilePath()
                    });
                }
                ConsoleTableFormatter.printTable("EVIDENCIAS DEL CASO #" + caseId,
                        new String[]{"ID", "Tipo", "Descripción", "Recolección", "Ruta Local"}, evRows, 40);
            }
            case 2 -> {
                service.verifyWritePermission();
                String name = ConsoleInputValidator.readRequiredText(SCANNER, "Nombre del documento (ej. Demanda.pdf): ");
                String type = ConsoleInputValidator.readRequiredText(SCANNER, "Formato / tipo (ej. PDF, DOCX): ");
                String path = ConsoleInputValidator.readRequiredText(SCANNER, "Ruta local del archivo (ej. C:\\casos\\demanda.pdf): ");
                LocalDate uploadDate = ConsoleInputValidator.readDate(SCANNER, "Fecha de registro (AAAA-MM-DD): ");
                Document doc = service.getCaseService().attachDocument(caseId, name, type, path, uploadDate);
                System.out.println("[ÉXITO] Documento #" + doc.getDocumentId() + " vinculado en data/cases.json.");
            }
            case 3 -> {
                service.verifyWritePermission();
                String description = ConsoleInputValidator.readRequiredText(SCANNER, "Descripción de la evidencia: ");
                String type = ConsoleInputValidator.readRequiredText(SCANNER, "Tipo de evidencia (ej. DOCUMENTAL, AUDIO, FOTO): ");
                String path = ConsoleInputValidator.readRequiredText(SCANNER, "Ruta local del archivo: ");
                LocalDate collectionDate = ConsoleInputValidator.readDate(SCANNER, "Fecha de recolección (AAAA-MM-DD): ");
                Evidence ev = service.getCaseService().attachEvidence(caseId, description, type, path, collectionDate);
                System.out.println("[ÉXITO] Evidencia #" + ev.getEvidenceId() + " vinculada en data/cases.json.");
            }
            default -> {
                // Return to main menu
            }
        }
    }

    // --- OP 9 (FR-009): CSV Reports & Audit Log ---

    private static void handleOperation9ReportsAndAudit() throws LegalSyncException {
        System.out.println("\n--- OPCIÓN 9: REPORTES CSV Y AUDITORÍA DEL SISTEMA ---");
        System.out.println("  1. Exportar reportes CSV (cases_report.csv y billing_report.csv)");
        System.out.println("  2. Ver vista previa tabular de reports/cases_report.csv");
        System.out.println("  3. Ver vista previa tabular de reports/billing_report.csv");
        System.out.println("  4. Consultar historial de auditoría (Solo Director y Socio)");
        System.out.println("  0. Volver al menú principal");

        int sub = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione una acción: ", 0, 4);
        switch (sub) {
            case 1 -> {
                List<Path> paths = service.getReportService().exportAllReports();
                System.out.println("[ÉXITO] Reportes CSV generados correctamente:");
                for (Path path : paths) {
                    System.out.println("  -> " + path.toAbsolutePath());
                }
            }
            case 2 -> previewCsvFile(
                    baseDirectory.resolve(CsvReportGenerator.REPORTS_DIRECTORY).resolve(CsvReportGenerator.CASES_REPORT_FILE),
                    "VISTA PREVIA: reports/cases_report.csv");
            case 3 -> previewCsvFile(
                    baseDirectory.resolve(CsvReportGenerator.REPORTS_DIRECTORY).resolve(CsvReportGenerator.BILLING_REPORT_FILE),
                    "VISTA PREVIA: reports/billing_report.csv");
            case 4 -> {
                List<AuditEntry> entries = service.getAuditLog();
                List<String[]> rows = new ArrayList<>();
                for (AuditEntry entry : entries) {
                    String time = (entry.getDateTime() != null)
                            ? entry.getDateTime().format(AuditEntry.DISPLAY_FORMATTER) : "N/A";
                    String role = (entry.getRole() != null) ? entry.getRole().getDisplayName() : "Sistema";
                    rows.add(new String[]{time, entry.getUserEmail(), role, entry.getDocketNumber(), entry.getAction()});
                }
                ConsoleTableFormatter.printTable(
                        "HISTORIAL CRONOLÓGICO DE AUDITORÍA (" + entries.size() + " registros)",
                        new String[]{"Fecha y Hora", "Usuario", "Rol", "Juicio", "Acción"},
                        rows,
                        42
                );
            }
            default -> {
                // Return to main menu
            }
        }
    }

    private static void previewCsvFile(Path csvPath, String title) throws LegalSyncException {
        if (!Files.exists(csvPath)) {
            service.getReportService().exportAllReports();
        }
        List<String[]> rows = service.getReportService().readCsvReport(csvPath);
        if (rows.isEmpty()) {
            System.out.println("[INFO] El reporte CSV no contiene filas.");
            return;
        }
        String[] headers = rows.get(0);
        List<String[]> dataRows = (rows.size() > 1) ? rows.subList(1, rows.size()) : new ArrayList<>();
        ConsoleTableFormatter.printTable(title, headers, dataRows, 26);
    }

    // --- Enum Selectors & Shared Table Printers ---

    private static Role selectRole() {
        Role[] roles = Role.values();
        System.out.println("Roles disponibles:");
        for (int i = 0; i < roles.length; i++) {
            System.out.println("  " + (i + 1) + ". " + roles[i].getDisplayName() + " (" + roles[i].name() + ")");
        }
        int choice = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione el rol (1-" + roles.length + "): ", 1, roles.length);
        return roles[choice - 1];
    }

    private static LegalCategory selectLegalCategory() {
        LegalCategory[] categories = LegalCategory.values();
        System.out.println("Categorías legales:");
        for (int i = 0; i < categories.length; i++) {
            System.out.println("  " + (i + 1) + ". " + categories[i].getDisplayName() + " (" + categories[i].name() + ")");
        }
        int choice = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione categoría (1-" + categories.length + "): ", 1, categories.length);
        return categories[choice - 1];
    }

    private static Priority selectPriority() {
        Priority[] priorities = Priority.values();
        System.out.println("Niveles de prioridad:");
        for (int i = 0; i < priorities.length; i++) {
            System.out.println("  " + (i + 1) + ". " + priorities[i].getDisplayName() + " (" + priorities[i].name() + ")");
        }
        int choice = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione prioridad (1-" + priorities.length + "): ", 1, priorities.length);
        return priorities[choice - 1];
    }

    private static CaseStatus selectCaseStatus() {
        CaseStatus[] statuses = CaseStatus.values();
        System.out.println("Estados del expediente:");
        for (int i = 0; i < statuses.length; i++) {
            System.out.println("  " + (i + 1) + ". " + statuses[i].getDisplayName() + " (" + statuses[i].name() + ")");
        }
        int choice = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione estado (1-" + statuses.length + "): ", 1, statuses.length);
        return statuses[choice - 1];
    }

    private static DeadlineType selectDeadlineType() {
        DeadlineType[] types = DeadlineType.values();
        System.out.println("Tipos de diligencia:");
        for (int i = 0; i < types.length; i++) {
            System.out.println("  " + (i + 1) + ". " + types[i].getDisplayName() + " (" + types[i].name() + ")");
        }
        int choice = ConsoleInputValidator.readIntInRange(SCANNER, "Seleccione tipo (1-" + types.length + "): ", 1, types.length);
        return types[choice - 1];
    }

    private static void printUsersTable(List<User> users) {
        List<String[]> rows = new ArrayList<>();
        for (User u : users) {
            rows.add(new String[]{
                    String.valueOf(u.getUserId()),
                    u.getName(),
                    u.getEmail(),
                    u.getRole().getDisplayName(),
                    u.isActive() ? "Activo" : "Inactivo"
            });
        }
        ConsoleTableFormatter.printTable("DIRECTORIO DE USUARIOS DEL ESTUDIO",
                new String[]{"ID", "Nombre", "Correo", "Rol", "Estado"}, rows, 32);
    }

    private static void printClientsTable(List<Client> clients) {
        List<String[]> rows = new ArrayList<>();
        for (Client c : clients) {
            rows.add(new String[]{
                    String.valueOf(c.getClientId()),
                    c.getIdNumber(),
                    c.getName(),
                    c.getPhone(),
                    c.getEmail(),
                    c.getAddress()
            });
        }
        ConsoleTableFormatter.printTable("CLIENTES REGISTRADOS",
                new String[]{"ID", "Cédula/RUC", "Nombre", "Teléfono", "Correo", "Dirección"}, rows, 28);
    }

    private static void printCasesTable(List<CaseFile> cases, String title) {
        List<String[]> rows = new ArrayList<>();
        for (CaseFile cf : cases) {
            String clientName = (cf.getClient() != null) ? cf.getClient().getName() : "N/A";
            String debtText = cf.isPaidInFull()
                    ? "PAGADO ($0.00)"
                    : String.format(Locale.US, "PENDIENTE ($%.2f)", cf.calculateTotalDebt());
            rows.add(new String[]{
                    String.valueOf(cf.getCaseId()),
                    cf.getDocketNumber(),
                    cf.getTitle(),
                    cf.getCategory().getDisplayName(),
                    cf.getPriority().getDisplayName(),
                    cf.getStatus().getDisplayName(),
                    clientName,
                    debtText
            });
        }
        ConsoleTableFormatter.printTable(title,
                new String[]{"ID", "Juicio", "Título", "Categoría", "Prioridad", "Estado", "Cliente", "Cuenta"},
                rows, 26);
    }

    private static void printScheduleTable(List<Deadline> deadlines) {
        List<String[]> rows = new ArrayList<>();
        for (Deadline dl : deadlines) {
            int remaining = dl.calculateRemainingDays();
            String daysText = dl.isCompleted()
                    ? "Completada"
                    : (remaining < 0 ? "Vencida (" + Math.abs(remaining) + " d)" : remaining + " días");
            rows.add(new String[]{
                    String.valueOf(dl.getDeadlineId()),
                    String.valueOf(dl.getCaseId()),
                    String.valueOf(dl.getTargetDate()),
                    daysText,
                    dl.getType().getDisplayName(),
                    dl.getAssignedUser(),
                    dl.isCompleted() ? "COMPLETADA" : "PENDIENTE",
                    dl.getDescription()
            });
        }
        ConsoleTableFormatter.printTable("CALENDARIO CRONOLÓGICO DE AUDIENCIAS Y TAREAS",
                new String[]{"ID", "Caso", "Fecha", "Días Rest.", "Tipo", "Asignado", "Estado", "Descripción"},
                rows, 28);
    }
}
