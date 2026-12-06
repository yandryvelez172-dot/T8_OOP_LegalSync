package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.ValidationException;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests verifying strict security validation against NoSQL operators,
 * HTML/JS injection, invisible control characters, invalid Ecuadorian IDs,
 * invalid emails/phones, non-positive amounts, and CSV formula injection.
 *
 * @author CodeLex Team, ESPE
 */
public class InputValidatorTest {

    @Test
    public void testRejectsNoSqlOperatorsAndInjectionPayloads() {
        String[] maliciousInputs = {
            "$ne",
            "{\"$gt\": \"\"}",
            "{admin: true}",
            "<script>alert(1)</script>",
            "</div><img onerror=alert(1)>",
            "javascript:void(0)"
        };

        for (String payload : maliciousInputs) {
            try {
                InputValidator.validateSafeText(payload, "Campo Prueba", 150, true);
                fail("Should reject malicious payload: " + payload);
            } catch (ValidationException expected) {
                assertEquals("ERR-UNSAFE-INPUT", expected.getErrorCode());
            }
        }
    }

    @Test
    public void testRejectsControlCharactersAndOversizedText() {
        try {
            InputValidator.validateSafeText("Hola\u0007Mundo", "Nombre", 100, true);
            fail("Control characters must be rejected.");
        } catch (ValidationException expected) {
            assertEquals("ERR-CONTROL-CHAR", expected.getErrorCode());
        }

        try {
            InputValidator.validateSafeText("A".repeat(25), "Título", 20, true);
            fail("Oversized text must be rejected.");
        } catch (ValidationException expected) {
            assertEquals("ERR-MAX-LENGTH", expected.getErrorCode());
        }
    }

    @Test
    public void testValidatesEmailsEcuadorianIdsPhonesAndPositiveAmounts() throws ValidationException {
        assertEquals("abogado@legalsync.ec", InputValidator.validateEmail("  abogado@legalsync.ec "));
        assertEquals("1715489632", InputValidator.validateEcuadorianIdNumber("1715489632"));
        assertEquals("1790012345001", InputValidator.validateEcuadorianIdNumber("1790012345001"));
        assertEquals("+593 99 123 4567", InputValidator.validatePhone("+593 99 123 4567", true));
        InputValidator.validatePositiveAmount(25.50, "Monto");

        String[] badEmails = {"invalido", "usuario@", "{$ne:1}@test.ec"};
        for (String badEmail : badEmails) {
            try {
                InputValidator.validateEmail(badEmail);
                fail("Invalid email should fail: " + badEmail);
            } catch (ValidationException expected) {
                assertNotNull(expected.getErrorCode());
            }
        }

        String[] badIds = {"123456789", "171548963A", "123456789012", "17900123450019"};
        for (String badId : badIds) {
            try {
                InputValidator.validateEcuadorianIdNumber(badId);
                fail("Invalid Ecuadorian ID should fail: " + badId);
            } catch (ValidationException expected) {
                assertEquals("ERR-INVALID-ID-NUMBER", expected.getErrorCode());
            }
        }

        try {
            InputValidator.validatePhone("123", true);
            fail("Short phone must be rejected.");
        } catch (ValidationException expected) {
            assertEquals("ERR-INVALID-PHONE", expected.getErrorCode());
        }

        try {
            InputValidator.validatePositiveAmount(0.0, "Monto");
            fail("Zero amount must be rejected.");
        } catch (ValidationException expected) {
            assertEquals("ERR-INVALID-AMOUNT", expected.getErrorCode());
        }
    }

    @Test
    public void testCsvInjectionSanitizationAndRfc4180Escaping() {
        assertEquals("'=cmd|'/C calc'!A0", InputValidator.sanitizeCsvCell("=cmd|'/C calc'!A0"));
        assertEquals("'+1+1", InputValidator.sanitizeCsvCell("+1+1"));
        assertEquals("'-2+3", InputValidator.sanitizeCsvCell("-2+3"));
        assertEquals("'@SUM(A1:A2)", InputValidator.sanitizeCsvCell("@SUM(A1:A2)"));
        assertEquals("Texto normal", InputValidator.sanitizeCsvCell("Texto normal"));

        String escapedFormula = CsvReportGenerator.escapeCsvField("=HYPERLINK(\"http://evil\",\"Click\")");
        assertTrue(escapedFormula.startsWith("\"'="));
    }
}
