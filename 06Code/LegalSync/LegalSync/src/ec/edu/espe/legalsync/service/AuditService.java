package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.exception.AuthenticationException;
import ec.edu.espe.legalsync.exception.LegalSyncException;
import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.exception.UnauthorizedActionException;
import ec.edu.espe.legalsync.model.AuditEntry;
import ec.edu.espe.legalsync.model.Permissible;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.User;
import ec.edu.espe.legalsync.utils.LegalSyncStorage;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Service managing the mandatory chronological audit trail (SRS FR-009.1,
 * FR-009.2, BR-006). Persists every state-changing event immediately and
 * restricts log consultation strictly to DIRECTOR and PARTNER roles.
 *
 * @author CodeLex Team, ESPE
 */
public class AuditService {

    private final LegalSyncStorage storage;
    private final List<AuditEntry> auditEntries;

    public AuditService(LegalSyncStorage storage) throws PersistenceException {
        this.storage = storage;
        this.auditEntries = new ArrayList<>(storage.loadAuditLog());
    }

    public void recordAction(User actor, String action, String docketNumber) throws PersistenceException {
        String email = (actor != null && actor.getEmail() != null) ? actor.getEmail() : "SYSTEM";
        Role role = (actor != null) ? actor.getRole() : null;
        recordSecurityEvent(email, role, action, docketNumber);
    }

    public void recordSecurityEvent(String email, Role role, String action, String reference)
            throws PersistenceException {
        String safeEmail = (email != null && !email.trim().isEmpty()) ? email.trim() : "SYSTEM";
        String safeAction = (action != null && !action.trim().isEmpty()) ? action.trim() : "UNKNOWN_ACTION";
        String safeRef = (reference != null && !reference.trim().isEmpty()) ? reference.trim() : "N/A";

        AuditEntry entry = new AuditEntry(LocalDateTime.now(), safeEmail, role, safeAction, safeRef);
        auditEntries.add(entry);
        storage.saveAuditLog(auditEntries);
    }

    /**
     * Retrieves the chronological audit trail enforcing FR-009.2: only
     * DIRECTOR and PARTNER accounts are permitted to view audit history.
     *
     * @param requester currently authenticated user
     * @return unmodifiable chronological list of audit entries
     * @throws LegalSyncException if not authenticated or unauthorized
     */
    public List<AuditEntry> getAuditLog(User requester) throws LegalSyncException {
        if (requester == null) {
            throw new AuthenticationException("ERR-AUTH", "Debe iniciar sesión para consultar el historial de auditoría.");
        }
        if (!requester.hasPermission(Permissible.PERMISSION_VIEW_AUDIT)) {
            throw new UnauthorizedActionException("ERR-AUDIT-DENIED",
                    "Acceso denegado: solo el Director Principal y los Socios pueden consultar la auditoría del sistema.");
        }
        return Collections.unmodifiableList(auditEntries);
    }

    public int getTotalEntriesCount() {
        return auditEntries.size();
    }
}
