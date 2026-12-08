package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalCategory;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Multi-criteria in-memory search engine for legal case files (SRS FR-005, Sec. 6).
 * Supports filtering by Case ID, Client Name, Legal Category, and Case Status
 * individually or in combination.
 *
 * @author CodeLex Team, ESPE
 */
public class SearchEngine {

    public CaseFile searchByCaseId(List<CaseFile> cases, int caseId) {
        if (cases == null || caseId <= 0) {
            return null;
        }
        for (CaseFile caseFile : cases) {
            if (caseFile != null && caseFile.getCaseId() == caseId) {
                return caseFile;
            }
        }
        return null;
    }

    public List<CaseFile> searchByClientName(List<CaseFile> cases, String clientNameQuery) {
        List<CaseFile> results = new ArrayList<>();
        if (cases == null || clientNameQuery == null || clientNameQuery.trim().isEmpty()) {
            return results;
        }
        String normalized = clientNameQuery.trim().toLowerCase();
        for (CaseFile caseFile : cases) {
            if (caseFile != null
                    && caseFile.getClient() != null
                    && caseFile.getClient().getName() != null
                    && caseFile.getClient().getName().toLowerCase().contains(normalized)) {
                results.add(caseFile);
            }
        }
        return results;
    }

    public List<CaseFile> filterByCategory(List<CaseFile> cases, LegalCategory category) {
        List<CaseFile> results = new ArrayList<>();
        if (cases == null || category == null) {
            return results;
        }
        for (CaseFile caseFile : cases) {
            if (caseFile != null && caseFile.getCategory() == category) {
                results.add(caseFile);
            }
        }
        return results;
    }

    public List<CaseFile> filterByStatus(List<CaseFile> cases, CaseStatus status) {
        List<CaseFile> results = new ArrayList<>();
        if (cases == null || status == null) {
            return results;
        }
        for (CaseFile caseFile : cases) {
            if (caseFile != null && caseFile.getStatus() == status) {
                results.add(caseFile);
            }
        }
        return results;
    }

    public List<CaseFile> searchByLawyerName(List<CaseFile> cases, String lawyerQuery) {
        List<CaseFile> results = new ArrayList<>();
        if (cases == null || lawyerQuery == null || lawyerQuery.trim().isEmpty()) {
            return results;
        }
        String normalized = lawyerQuery.trim().toLowerCase(Locale.ROOT);
        for (CaseFile caseFile : cases) {
            if (caseFile != null && matchesLawyerQuery(caseFile, normalized)) {
                results.add(caseFile);
            }
        }
        return results;
    }

    public List<CaseFile> filterByLawyer(List<CaseFile> cases, Lawyer lawyer) {
        List<CaseFile> results = new ArrayList<>();
        if (cases == null || lawyer == null) {
            return results;
        }
        for (CaseFile caseFile : cases) {
            if (caseFile != null && hasAssignedLawyer(caseFile, lawyer)) {
                results.add(caseFile);
            }
        }
        return results;
    }

    public List<CaseFile> searchMultiCriteria(List<CaseFile> cases, Integer caseId,
            String clientNameQuery, LegalCategory category, CaseStatus status) {
        return searchMultiCriteria(cases, caseId, clientNameQuery, category, status, null);
    }

    public List<CaseFile> searchMultiCriteria(List<CaseFile> cases, Integer caseId,
            String clientNameQuery, LegalCategory category, CaseStatus status, String lawyerQuery) {
        List<CaseFile> results = new ArrayList<>();
        if (cases == null) {
            return results;
        }
        String normalizedName = (clientNameQuery != null && !clientNameQuery.trim().isEmpty())
                ? clientNameQuery.trim().toLowerCase(Locale.ROOT)
                : null;
        String normalizedLawyer = (lawyerQuery != null && !lawyerQuery.trim().isEmpty())
                ? lawyerQuery.trim().toLowerCase(Locale.ROOT)
                : null;

        for (CaseFile caseFile : cases) {
            if (caseFile == null) {
                continue;
            }
            if (caseId != null && caseFile.getCaseId() != caseId) {
                continue;
            }
            if (normalizedName != null) {
                if (caseFile.getClient() == null
                        || caseFile.getClient().getName() == null
                        || !caseFile.getClient().getName().toLowerCase(Locale.ROOT).contains(normalizedName)) {
                    continue;
                }
            }
            if (category != null && caseFile.getCategory() != category) {
                continue;
            }
            if (status != null && caseFile.getStatus() != status) {
                continue;
            }
            if (normalizedLawyer != null && !matchesLawyerQuery(caseFile, normalizedLawyer)) {
                continue;
            }
            results.add(caseFile);
        }
        return results;
    }

    private static boolean matchesLawyerQuery(CaseFile caseFile, String normalizedQuery) {
        for (Lawyer lawyer : caseFile.getAssignedLawyers()) {
            if (lawyer == null) {
                continue;
            }
            String name = lawyer.getName();
            String email = lawyer.getEmail();
            if ((name != null && name.toLowerCase(Locale.ROOT).contains(normalizedQuery))
                    || (email != null && email.toLowerCase(Locale.ROOT).contains(normalizedQuery))) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAssignedLawyer(CaseFile caseFile, Lawyer target) {
        for (Lawyer assigned : caseFile.getAssignedLawyers()) {
            if (assigned == null) {
                continue;
            }
            boolean sameId = target.getUserId() > 0 && assigned.getUserId() > 0
                    && target.getUserId() == assigned.getUserId();
            boolean sameEmail = target.getEmail() != null && assigned.getEmail() != null
                    && !target.getEmail().trim().isEmpty()
                    && target.getEmail().trim().equalsIgnoreCase(assigned.getEmail().trim());
            if (assigned == target || sameId || sameEmail) {
                return true;
            }
        }
        return false;
    }
}
