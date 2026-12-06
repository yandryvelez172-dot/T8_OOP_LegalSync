package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.User;
import java.util.ArrayList;
import java.util.List;

/**
 * Backward-compatible static utility facade delegating all JSON and CSV
 * operations to {@link JsonFileManager} (Gson UTF-8) and
 * {@link CsvReportGenerator} (RFC 4180).
 *
 * @author CodeLex Team, ESPE
 */
public final class FileManager {

    public static final String DATA_DIR = JsonFileManager.DATA_DIRECTORY;
    public static final String REPORTS_DIR = JsonFileManager.REPORTS_DIRECTORY;
    public static final String USERS_JSON = DATA_DIR + "/" + JsonFileManager.USERS_FILE;
    public static final String CLIENTS_JSON = DATA_DIR + "/" + JsonFileManager.CLIENTS_FILE;
    public static final String CASES_JSON = DATA_DIR + "/" + JsonFileManager.CASES_FILE;
    public static final String AUDIT_JSON = DATA_DIR + "/" + JsonFileManager.AUDIT_FILE;
    public static final String CASES_CSV = REPORTS_DIR + "/" + CsvReportGenerator.CASES_REPORT_FILE;
    public static final String BILLING_CSV = REPORTS_DIR + "/" + CsvReportGenerator.BILLING_REPORT_FILE;

    private static final JsonFileManager JSON_MANAGER = new JsonFileManager();
    private static final CsvReportGenerator CSV_GENERATOR = new CsvReportGenerator();

    private FileManager() {
    }

    public static void ensureDirectories() {
        try {
            JSON_MANAGER.initializeStorage();
        } catch (PersistenceException e) {
            System.err.println("[ERROR DE PERSISTENCIA] " + e.getMessage());
        }
    }

    public static void saveUsersToJson(List<User> users) {
        try {
            JSON_MANAGER.saveUsers(users);
        } catch (PersistenceException e) {
            System.err.println("[ERROR DE PERSISTENCIA] " + e.getMessage());
        }
    }

    public static List<User> loadUsersFromJson() {
        try {
            return JSON_MANAGER.loadUsers();
        } catch (PersistenceException e) {
            System.err.println("[ERROR DE PERSISTENCIA] " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public static void saveClientsToJson(List<Client> clients) {
        try {
            JSON_MANAGER.saveClients(clients);
        } catch (PersistenceException e) {
            System.err.println("[ERROR DE PERSISTENCIA] " + e.getMessage());
        }
    }

    public static List<Client> loadClientsFromJson() {
        try {
            return JSON_MANAGER.loadClients();
        } catch (PersistenceException e) {
            System.err.println("[ERROR DE PERSISTENCIA] " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public static void saveAuditToJson(List<AuditEntry> entries) {
        try {
            JSON_MANAGER.saveAuditLog(entries);
        } catch (PersistenceException e) {
            System.err.println("[ERROR DE PERSISTENCIA] " + e.getMessage());
        }
    }

    public static List<AuditEntry> loadAuditFromJson() {
        try {
            return JSON_MANAGER.loadAuditLog();
        } catch (PersistenceException e) {
            System.err.println("[ERROR DE PERSISTENCIA] " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public static void saveCasesToJson(List<CaseFile> cases) {
        try {
            JSON_MANAGER.saveCases(cases);
        } catch (PersistenceException e) {
            System.err.println("[ERROR DE PERSISTENCIA] " + e.getMessage());
        }
    }

    public static List<CaseFile> loadCasesFromJson(List<Client> knownClients) {
        try {
            return JSON_MANAGER.loadCases();
        } catch (PersistenceException e) {
            System.err.println("[ERROR DE PERSISTENCIA] " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public static boolean generateCsvReports(List<CaseFile> cases) {
        try {
            CSV_GENERATOR.exportCasesReport(cases);
            CSV_GENERATOR.exportBillingReport(cases);
            return true;
        } catch (PersistenceException e) {
            System.err.println("[ERROR DE REPORTES CSV] " + e.getMessage());
            return false;
        }
    }
}
