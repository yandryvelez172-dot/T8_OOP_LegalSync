package ec.edu.espe.legalsync.model;

import java.util.List;

/**
 * Polymorphic contract for Role-Based Access Control (RBAC) across the
 * six-tier staff hierarchy (FR-001, NFR-004).
 *
 * @author CodeLex Team, ESPE
 */
public interface Permissible {

    String PERMISSION_MANAGE_USERS = "MANAGE_USERS";
    String PERMISSION_WRITE = "WRITE";
    String PERMISSION_READ = "READ";
    String PERMISSION_VIEW_AUDIT = "VIEW_AUDIT";
    String PERMISSION_EXPORT_REPORTS = "EXPORT_REPORTS";
    String PERMISSION_ISSUE_DISPOSITIONS = "ISSUE_DISPOSITIONS";

    /**
     * Evaluates whether the principal is authorized to execute the given operation.
     *
     * @param permission permission identifier constant
     * @return true if allowed, false otherwise
     */
    boolean hasPermission(String permission);

    /**
     * Returns the assigned role of the principal.
     *
     * @return current role
     */
    Role getRole();

    /**
     * Returns the ordered list of console menu option numbers visible to this role.
     *
     * @return immutable list of allowed menu options
     */
    List<Integer> getAllowedMenuOptions();

    /**
     * Returns a concise Spanish summary of the user's permissions for console display.
     *
     * @return Spanish description of role privileges
     */
    String getRoleCapabilitiesSummary();
}
