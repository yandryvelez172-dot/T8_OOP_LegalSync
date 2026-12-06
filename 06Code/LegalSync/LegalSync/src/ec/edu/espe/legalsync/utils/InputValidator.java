package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.ValidationException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Strict input validation and sanitization utility protecting domain services
 * against NoSQL operator injection, HTML/JavaScript injection, invisible
 * control characters, malformed Ecuadorian ID numbers/emails/phones,
 * non-positive monetary amounts, and CSV formula injection.
 *
 * @author CodeLex Team, ESPE
 */
public final class InputValidator {

    public static final int DEFAULT_MAX_TEXT_LENGTH = 150;
    public static final int MAX_ADDRESS_LENGTH = 220;
    public static final int MAX_DESCRIPTION_LENGTH = 400;
    public static final int MAX_EMAIL_LENGTH = 120;
    public static final int MAX_PASSWORD_LENGTH = 128;
    public static final int MAX_PATH_LENGTH = 260;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");

    private static final Pattern ECUADORIAN_ID_PATTERN =
            Pattern.compile("^(\\d{10}|\\d{13})$");

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^[0-9+\\-\\s()]{7,20}$");

    private InputValidator() {
    }

    /**
     * Validates a text field against null/blank rules, length bounds, NoSQL
     * operators ({@code $}, {@code {}, {@code }}), HTML/JS injection tokens,
     * and invisible control characters.
     *
     * @param value raw user input
     * @param fieldLabel Spanish field label for user-facing validation errors
     * @param maxLength maximum allowed character length
     * @param required whether non-blank content is mandatory
     * @return trimmed safe text (never null when valid)
     * @throws ValidationException if validation or security checks fail
     */
    public static String validateSafeText(String value, String fieldLabel, int maxLength, boolean required)
            throws ValidationException {
        if (value == null || value.trim().isEmpty()) {
            if (required) {
                throw new ValidationException("ERR-REQUIRED-FIELD",
                        "El campo '" + fieldLabel + "' es obligatorio y no puede quedar vacío.");
            }
            return "";
        }

        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ValidationException("ERR-MAX-LENGTH",
                    "El campo '" + fieldLabel + "' excede la longitud máxima permitida (" + maxLength + " caracteres).");
        }

        rejectUnsafeTokensAndControlChars(trimmed, fieldLabel, false);
        return trimmed;
    }

    /**
     * Validates a single-line login identifier (email) against injection
     * payloads and control characters before querying MongoDB Atlas.
     *
     * @param email raw login email
     * @return trimmed safe email
     * @throws ValidationException if unsafe characters or invalid format are present
     */
    public static String validateEmail(String email) throws ValidationException {
        String clean = validateSafeText(email, "Correo electrónico", MAX_EMAIL_LENGTH, true);
        if (!EMAIL_PATTERN.matcher(clean).matches()) {
            throw new ValidationException("ERR-INVALID-EMAIL",
                    "Correo electrónico inválido: '" + clean + "'.");
        }
        return clean;
    }

    /**
     * Validates an Ecuadorian national ID (Cédula, 10 digits) or RUC (13 digits).
     *
     * @param idNumber raw ID string
     * @return validated 10- or 13-digit numeric identifier
     * @throws ValidationException if the ID contains non-digits or invalid length
     */
    public static String validateEcuadorianIdNumber(String idNumber) throws ValidationException {
        String clean = validateSafeText(idNumber, "Cédula / RUC", 30, true);
        if (!ECUADORIAN_ID_PATTERN.matcher(clean).matches()) {
            throw new ValidationException("ERR-INVALID-ID-NUMBER",
                    "La Cédula o RUC debe contener exactamente 10 o 13 dígitos numéricos.");
        }
        return clean;
    }

    /**
     * Validates a contact phone string allowing standard digits, spaces,
     * parentheses, {@code +}, and {@code -}, requiring between 7 and 15 digits.
     *
     * @param phone raw phone string
     * @param required whether a non-empty phone is mandatory
     * @return trimmed valid phone string
     * @throws ValidationException if malformed
     */
    public static String validatePhone(String phone, boolean required) throws ValidationException {
        String clean = validateSafeText(phone, "Teléfono / Contacto", 20, required);
        if (clean.isEmpty()) {
            return "";
        }
        if (!PHONE_PATTERN.matcher(clean).matches()) {
            throw new ValidationException("ERR-INVALID-PHONE",
                    "El teléfono '" + clean + "' contiene caracteres no permitidos o longitud inválida.");
        }
        int digitCount = 0;
        for (int i = 0; i < clean.length(); i++) {
            if (Character.isDigit(clean.charAt(i))) {
                digitCount++;
            }
        }
        if (digitCount < 7 || digitCount > 15) {
            throw new ValidationException("ERR-INVALID-PHONE",
                    "El número telefónico debe contener entre 7 y 15 dígitos.");
        }
        return clean;
    }

    /**
     * Validates that a monetary amount is finite and strictly greater than zero.
     *
     * @param amount numeric value
     * @param fieldLabel Spanish field label
     * @throws ValidationException if NaN, infinite, zero, or negative
     */
    public static void validatePositiveAmount(double amount, String fieldLabel) throws ValidationException {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0.0) {
            throw new ValidationException("ERR-INVALID-AMOUNT",
                    "El campo '" + fieldLabel + "' debe ser un monto numérico estrictamente positivo (> $0.00).");
        }
    }

    /**
     * Validates a local file path for attachments against blank values, length
     * limits, injection markers, and control characters while allowing Windows
     * drive letters and separators.
     *
     * @param filePath local path
     * @return trimmed safe path
     * @throws ValidationException if invalid
     */
    public static String validateFilePath(String filePath) throws ValidationException {
        return validateSafeText(filePath, "Ruta de archivo local", MAX_PATH_LENGTH, true);
    }

    /**
     * Validates a password string for control characters and excessive length
     * without stripping special password symbols such as {@code $} unless
     * control/script vectors appear.
     *
     * @param password candidate password
     * @param fieldLabel Spanish field label
     * @param required whether password must be non-empty
     * @throws ValidationException if invalid
     */
    public static void validatePasswordSafety(String password, String fieldLabel, boolean required)
            throws ValidationException {
        if (password == null || password.isEmpty()) {
            if (required) {
                throw new ValidationException("ERR-REQUIRED-FIELD",
                        "El campo '" + fieldLabel + "' es obligatorio y no puede quedar vacío.");
            }
            return;
        }
        if (password.length() > MAX_PASSWORD_LENGTH) {
            throw new ValidationException("ERR-MAX-LENGTH",
                    "El campo '" + fieldLabel + "' excede los " + MAX_PASSWORD_LENGTH + " caracteres permitidos.");
        }
        for (int i = 0; i < password.length(); i++) {
            char ch = password.charAt(i);
            if (ch < 0x20 || ch == 0x7F) {
                throw new ValidationException("ERR-CONTROL-CHAR",
                        "El campo '" + fieldLabel + "' contiene caracteres de control no permitidos.");
            }
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (lower.contains("<script") || lower.contains("</") || lower.contains("javascript:")) {
            throw new ValidationException("ERR-UNSAFE-INPUT",
                    "El campo '" + fieldLabel + "' contiene secuencias HTML/JavaScript no permitidas.");
        }
    }

    /**
     * Sanitizes a cell value against CSV Formula Injection (DDE/Excel/Calc
     * execution) by prefixing {@code '} to any cell starting with {@code =},
     * {@code +}, {@code -}, or {@code @}.
     *
     * @param cellValue raw cell text
     * @return CSV-injection-safe cell text
     */
    public static String sanitizeCsvCell(String cellValue) {
        if (cellValue == null) {
            return "";
        }
        if (cellValue.isEmpty()) {
            return "";
        }
        int firstNonSpace = 0;
        while (firstNonSpace < cellValue.length() && Character.isWhitespace(cellValue.charAt(firstNonSpace))) {
            firstNonSpace++;
        }
        if (firstNonSpace < cellValue.length()) {
            char trigger = cellValue.charAt(firstNonSpace);
            if (trigger == '=' || trigger == '+' || trigger == '-' || trigger == '@') {
                return "'" + cellValue;
            }
        }
        return cellValue;
    }

    private static void rejectUnsafeTokensAndControlChars(String text, String fieldLabel, boolean allowNewLines)
            throws ValidationException {
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            boolean isAllowedWhitespace = allowNewLines && (ch == '\n' || ch == '\r' || ch == '\t');
            if ((ch < 0x20 && !isAllowedWhitespace) || ch == 0x7F) {
                throw new ValidationException("ERR-CONTROL-CHAR",
                        "El campo '" + fieldLabel + "' contiene caracteres de control invisibles no permitidos.");
            }
            if (ch == '$' || ch == '{' || ch == '}') {
                throw new ValidationException("ERR-UNSAFE-INPUT",
                        "El campo '" + fieldLabel
                        + "' contiene caracteres u operadores reservados no permitidos ($, {, }).");
            }
        }

        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("<script")
                || lower.contains("</")
                || lower.contains("javascript:")
                || lower.contains("<iframe")
                || lower.contains("onerror=")
                || lower.contains("onload=")) {
            throw new ValidationException("ERR-UNSAFE-INPUT",
                    "El campo '" + fieldLabel + "' contiene etiquetas HTML o scripts no permitidos.");
        }
    }
}
