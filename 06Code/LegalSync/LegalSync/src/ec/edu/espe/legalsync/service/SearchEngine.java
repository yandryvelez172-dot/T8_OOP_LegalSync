package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.LegalCategory;
import java.util.ArrayList;
import java.util.List;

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

    public List<CaseFile> searchMultiCriteria(List<CaseFile> cases, Integer caseId,
            String clientNameQuery, LegalCategory category, CaseStatus status) {
        List<CaseFile> results = new ArrayList<>();
        if (cases == null) {
            return results;
        }
        String normalizedName = (clientNameQuery != null && !clientNameQuery.trim().isEmpty())
                ? clientNameQuery.trim().toLowerCase()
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
                        || !caseFile.getClient().getName().toLowerCase().contains(normalizedName)) {
                    continue;
                }
            }
            if (category != null && caseFile.getCategory() != category) {
                continue;
            }
            if (status != null && caseFile.getStatus() != status) {
                continue;
            }
            results.add(caseFile);
        }
        return results;
    }
}
