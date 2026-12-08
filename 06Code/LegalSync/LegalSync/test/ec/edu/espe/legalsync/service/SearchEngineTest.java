package ec.edu.espe.legalsync.service;

import ec.edu.espe.legalsync.model.CaseFile;
import ec.edu.espe.legalsync.model.CaseStatus;
import ec.edu.espe.legalsync.model.Client;
import ec.edu.espe.legalsync.model.Defendant;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalCategory;
import ec.edu.espe.legalsync.model.Priority;
import ec.edu.espe.legalsync.model.Role;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests for {@link SearchEngine} multi-criteria filtering by Case ID,
 * Client Name, Legal Category, and Case Status (FR-005, SRS Section 11).
 *
 * @author CodeLex Team, ESPE
 */
public class SearchEngineTest {

    private SearchEngine searchEngine;
    private List<CaseFile> sampleCases;

    @Before
    public void setUp() {
        searchEngine = new SearchEngine();

        Lawyer director = new Lawyer(1, "Director Principal", "director@legalsync.ec",
                "admin123", Role.DIRECTOR, true, "Director Principal", "MAT-17-2026-001");

        Client c1 = new Client(1, "1715489632", "María José Peña", "0991234567", "mpena@correo.ec", "Quito");
        Client c2 = new Client(2, "1790012345001", "Carlos Andrés Vaca", "0987654321", "cvaca@correo.ec", "Quito");
        Defendant d1 = new Defendant(1, "1708899441", "Jorge Ibáñez", "0994455667", "Quito");
        Defendant d2 = new Defendant(2, "1722334455", "Empresa XYZ", "022456789", "Quito");

        CaseFile case1 = new CaseFile(101, "17203-2026-00451", "Demanda de alimentos",
                "Sumario", LegalCategory.FAMILY, Priority.HIGH,
                "Unidad Familia Norte", CaseStatus.ACTIVE, LocalDate.of(2026, 10, 10),
                c1, d1, director);
        CaseFile case2 = new CaseFile(102, "17230-2026-01109", "Reclamo laboral",
                "Sumario", LegalCategory.LABOR, Priority.MEDIUM,
                "Unidad Trabajo Quito", CaseStatus.PASSIVE, LocalDate.of(2026, 9, 5),
                c2, d2, director);
        CaseFile case3 = new CaseFile(103, "17282-2026-00912", "Proceso penal de tránsito",
                "Directo", LegalCategory.CRIMINAL, Priority.HIGH,
                "Unidad Penal Quito", CaseStatus.ACTIVE, LocalDate.of(2026, 10, 20),
                c1, d2, director);

        sampleCases = Arrays.asList(case1, case2, case3);
    }

    @Test
    public void testSearchByCaseIdFindsExactMatch() {
        CaseFile found = searchEngine.searchByCaseId(sampleCases, 102);
        assertNotNull(found);
        assertEquals("17230-2026-01109", found.getDocketNumber());
        assertNull(searchEngine.searchByCaseId(sampleCases, 999));
    }

    @Test
    public void testSearchByClientNameMatchesCaseInsensitivePartialName() {
        List<CaseFile> results = searchEngine.searchByClientName(sampleCases, "peña");
        assertEquals(2, results.size());
    }

    @Test
    public void testFilterByCategoryReturnsExactBranch() {
        List<CaseFile> familyCases = searchEngine.filterByCategory(sampleCases, LegalCategory.FAMILY);
        assertEquals(1, familyCases.size());
        assertEquals(101, familyCases.get(0).getCaseId());

        List<CaseFile> civilCases = searchEngine.filterByCategory(sampleCases, LegalCategory.CIVIL);
        assertTrue(civilCases.isEmpty());
    }

    @Test
    public void testFilterByStatusSeparatesActiveAndPassiveCases() {
        List<CaseFile> activeCases = searchEngine.filterByStatus(sampleCases, CaseStatus.ACTIVE);
        List<CaseFile> passiveCases = searchEngine.filterByStatus(sampleCases, CaseStatus.PASSIVE);

        assertEquals(2, activeCases.size());
        assertEquals(1, passiveCases.size());
        assertEquals(102, passiveCases.get(0).getCaseId());
    }

    @Test
    public void testMultiCriteriaCombinedSearch() {
        List<CaseFile> combined = searchEngine.searchMultiCriteria(
                sampleCases, null, "María", LegalCategory.CRIMINAL, CaseStatus.ACTIVE);
        assertEquals(1, combined.size());
        assertEquals(103, combined.get(0).getCaseId());
    }

    @Test
    public void testSearchByLawyerMatchesPrimaryAndSecondaryAssignedLawyers() {
        Lawyer partner = new Lawyer(2, "Dra. Verónica Núñez", "socia@legalsync.ec",
                "admin123", Role.PARTNER, true, "Socia Principal", "MAT-17-2021-088");
        Lawyer associate = new Lawyer(3, "Abg. Carlos Mendoza", "asociado@legalsync.ec",
                "admin123", Role.ASSOCIATE_LAWYER, true, "Abogado Asociado", "MAT-17-2022-114");

        sampleCases.get(0).addAssignedLawyer(partner);
        sampleCases.get(2).addAssignedLawyer(associate);

        List<CaseFile> partnerMatches = searchEngine.searchByLawyerName(sampleCases, "Verónica");
        assertEquals(1, partnerMatches.size());
        assertEquals(101, partnerMatches.get(0).getCaseId());

        List<CaseFile> associateMatches = searchEngine.filterByLawyer(sampleCases, associate);
        assertEquals(1, associateMatches.size());
        assertEquals(103, associateMatches.get(0).getCaseId());

        List<CaseFile> combined = searchEngine.searchMultiCriteria(
                sampleCases, null, "María", LegalCategory.FAMILY, CaseStatus.ACTIVE, "socia@legalsync.ec");
        assertEquals(1, combined.size());
        assertEquals(101, combined.get(0).getCaseId());
    }
}
