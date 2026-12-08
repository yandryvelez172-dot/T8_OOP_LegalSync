package ec.edu.espe.legalsync.model;

import com.google.gson.Gson;
import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.utils.JsonFileManager;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests for {@link CaseFile} financial debt calculations, payment status,
 * mandatory field validation, and UML composition (SRS Section 11).
 *
 * @author CodeLex Team, ESPE
 */
public class CaseFileTest {

    private CaseFile caseFile;

    @Before
    public void setUp() {
        Client client = new Client(1, "1715489632", "María José Peña", "0991234567",
                "mpena@correo.ec", "Av. 6 de Diciembre, Quito");
        Defendant defendant = new Defendant(1, "1708899441", "Jorge Luis Ibáñez",
                "0994455667", "Carcelén, Quito");
        Lawyer lawyer = new Lawyer(1, "Director Principal", "director@legalsync.ec",
                "admin123", Role.DIRECTOR, true, "Director Principal", "MAT-17-2026-001");

        this.caseFile = new CaseFile(
                101, "17203-2026-00451", "Demanda de alimentos",
                "Procedimiento Sumario", LegalCategory.FAMILY, Priority.HIGH,
                "Unidad Judicial de Familia Norte Quito", CaseStatus.ACTIVE,
                LocalDate.of(2026, 10, 10), client, defendant, lawyer
        );
    }

    @Test
    public void testValidateMandatoryFieldsReturnsTrueWhenComplete() {
        assertTrue(caseFile.validateMandatoryFields());
    }

    @Test
    public void testValidateMandatoryFieldsReturnsFalseWhenIncomplete() {
        CaseFile emptyCase = new CaseFile();
        assertFalse(emptyCase.validateMandatoryFields());
    }

    @Test
    public void testCalculateTotalDebtWithMixedPaidAndUnpaidExpenses() throws ValidationException {
        caseFile.addExpense(new Expense(1, 101, "Copias certificadas", 5.00, LocalDate.of(2026, 10, 12), false));
        caseFile.addExpense(new Expense(2, 101, "Tasa de citación judicial", 15.50, LocalDate.of(2026, 10, 15), false));
        caseFile.addExpense(new Expense(3, 101, "Honorario inicial", 100.00, LocalDate.of(2026, 10, 10), true));

        assertEquals(120.50, caseFile.calculateTotalBilled(), 0.001);
        assertEquals(100.00, caseFile.calculateTotalPaid(), 0.001);
        assertEquals(20.50, caseFile.calculateTotalDebt(), 0.001);
        assertFalse(caseFile.isPaidInFull());
    }

    @Test
    public void testIsPaidInFullBecomesTrueWhenAllExpensesMarkedPaid() throws ValidationException {
        Expense exp1 = new Expense(1, 101, "Copias certificadas", 5.00, LocalDate.of(2026, 10, 12), false);
        Expense exp2 = new Expense(2, 101, "Notificación judicial", 12.00, LocalDate.of(2026, 10, 14), false);
        caseFile.addExpense(exp1);
        caseFile.addExpense(exp2);

        assertFalse(caseFile.isPaidInFull());
        exp1.markAsPaid();
        assertEquals(12.00, caseFile.calculateTotalDebt(), 0.001);
        assertFalse(caseFile.isPaidInFull());

        exp2.markAsPaid();
        assertEquals(0.00, caseFile.calculateTotalDebt(), 0.001);
        assertTrue(caseFile.isPaidInFull());
    }

    @Test
    public void testEmptyExpensesMeansZeroDebtAndPaidInFull() {
        assertEquals(0.00, caseFile.calculateTotalDebt(), 0.001);
        assertTrue(caseFile.isPaidInFull());
    }

    @Test(expected = ValidationException.class)
    public void testNegativeExpenseAmountThrowsValidationException() throws ValidationException {
        new Expense(1, 101, "Gasto inválido", -10.00, LocalDate.now(), false);
    }

    @Test
    public void testCompositionAddsDocumentsAndEvidences() {
        caseFile.addDocument(new Document(1, "Demanda.pdf", "PDF", "C:\\casos\\demanda.pdf", LocalDate.now()));
        caseFile.addEvidence(new Evidence(1, "Comprobante bancario", "DOCUMENTAL", "C:\\casos\\ev1.pdf", LocalDate.now()));

        assertEquals(1, caseFile.getDocuments().size());
        assertEquals(1, caseFile.getEvidences().size());
    }

    @Test
    public void testMultipleAssignedLawyersDeduplicatesAndSyncsPrimaryLawyer() {
        Lawyer partner = new Lawyer(2, "Dra. Verónica Núñez", "socia@legalsync.ec",
                "admin123", Role.PARTNER, true, "Socia Principal", "MAT-17-2021-088");
        Lawyer associate = new Lawyer(3, "Abg. Carlos Mendoza", "asociado@legalsync.ec",
                "admin123", Role.ASSOCIATE_LAWYER, true, "Abogado Asociado", "MAT-17-2022-114");
        Lawyer duplicatePartnerById = new Lawyer(2, "Dra. Verónica Núñez", "otra@legalsync.ec",
                "admin123", Role.PARTNER, true, "Socia Principal", "MAT-17-2021-088");
        Lawyer duplicateAssociateByEmail = new Lawyer(0, "Abg. Carlos Mendoza", "ASOCIADO@legalsync.ec",
                "admin123", Role.ASSOCIATE_LAWYER, true, "Abogado Asociado", "MAT-17-2022-114");

        caseFile.setAssignedLawyers(Arrays.asList(
                partner, associate, duplicatePartnerById, duplicateAssociateByEmail, null));

        assertEquals(2, caseFile.getAssignedLawyers().size());
        assertEquals(partner.getUserId(), caseFile.getAssignedLawyer().getUserId());
        assertEquals("Dra. Verónica Núñez, Abg. Carlos Mendoza", caseFile.getAssignedLawyersDisplay());
        assertTrue(caseFile.validateMandatoryFields());

        Lawyer junior = new Lawyer(4, "Abg. Mateo Paredes", "junior@legalsync.ec",
                "admin123", Role.JUNIOR_LAWYER, true, "Abogado Junior", "MAT-17-2024-205");
        assertTrue(caseFile.addAssignedLawyer(junior));
        assertFalse(caseFile.addAssignedLawyer(associate));
        assertEquals(3, caseFile.getAssignedLawyers().size());

        assertTrue(caseFile.removeAssignedLawyer(partner));
        assertEquals(2, caseFile.getAssignedLawyers().size());
        assertEquals(associate.getUserId(), caseFile.getAssignedLawyer().getUserId());

        assertTrue(caseFile.removeAssignedLawyer(associate));
        assertTrue(caseFile.removeAssignedLawyer(junior));
        assertTrue(caseFile.getAssignedLawyers().isEmpty());
        assertNull(caseFile.getAssignedLawyer());
        assertEquals("N/A", caseFile.getAssignedLawyersDisplay());
        assertFalse(caseFile.validateMandatoryFields());
    }

    @Test
    public void testLegacyJsonWithOnlyAssignedLawyerDeserializesBackwardsCompatibly() {
        String legacyJson = """
                {
                  "caseId": 777,
                  "docketNumber": "17203-2025-00777",
                  "title": "Caso legado con un solo abogado",
                  "processClass": "Ordinario",
                  "category": "CIVIL",
                  "priority": "MEDIUM",
                  "judicialUnit": "Unidad Judicial Civil Quito",
                  "status": "ACTIVE",
                  "openingDate": "2025-05-10",
                  "client": {
                    "clientId": 1,
                    "idNumber": "1715489632",
                    "name": "María José Peña",
                    "phone": "0991234567",
                    "email": "mpena@correo.ec",
                    "address": "Quito"
                  },
                  "defendant": {
                    "defendantId": 1,
                    "idNumber": "1708899441",
                    "name": "Jorge Luis Ibáñez",
                    "contactInfo": "0994455667",
                    "address": "Quito"
                  },
                  "assignedLawyer": {
                    "userId": 2,
                    "name": "Dra. Verónica Núñez",
                    "email": "socia@legalsync.ec",
                    "password": "",
                    "role": "PARTNER",
                    "active": true,
                    "position": "Socia Principal",
                    "licenseNumber": "MAT-17-2021-088"
                  }
                }
                """;

        Gson gson = JsonFileManager.createConfiguredGson();
        CaseFile legacyCase = gson.fromJson(legacyJson, CaseFile.class);

        assertNotNull(legacyCase);
        assertNotNull(legacyCase.getAssignedLawyer());
        List<Lawyer> lawyers = legacyCase.getAssignedLawyers();
        assertEquals(1, lawyers.size());
        assertEquals("Dra. Verónica Núñez", lawyers.get(0).getName());
        assertEquals(legacyCase.getAssignedLawyer().getEmail(), lawyers.get(0).getEmail());
        assertEquals("Dra. Verónica Núñez", legacyCase.getAssignedLawyersDisplay());
        assertTrue(legacyCase.validateMandatoryFields());
    }
}
