package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.User;
import java.util.List;

/**
 * High-level storage facade contract aggregating all LegalSync entity
 * repositories. Services depend exclusively on this abstraction so alternative
 * backends (such as MongoDB) can be swapped in without modifying business logic.
 *
 * @author CodeLex Team, ESPE
 */
public interface LegalSyncStorage {

    void initializeStorage() throws PersistenceException;

    List<User> loadUsers() throws PersistenceException;

    void saveUsers(List<User> users) throws PersistenceException;

    List<Client> loadClients() throws PersistenceException;

    void saveClients(List<Client> clients) throws PersistenceException;

    boolean deleteClient(int clientId) throws PersistenceException;

    List<CaseFile> loadCases() throws PersistenceException;

    void saveCases(List<CaseFile> cases) throws PersistenceException;

    List<AuditEntry> loadAuditLog() throws PersistenceException;

    void saveAuditLog(List<AuditEntry> auditLog) throws PersistenceException;
}
