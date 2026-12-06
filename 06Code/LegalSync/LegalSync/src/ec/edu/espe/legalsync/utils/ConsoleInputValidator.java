package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.ValidationException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Scanner;
import java.util.regex.Pattern;

/**
 * Centralized keyboard input validation utility preventing crashes from invalid
 * console inputs (SRS NFR-001, NFR-005, R-001).
 *
 * @author CodeLex Team, ESPE
 */
public final class ConsoleInputValidator {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");

    private ConsoleInputValidator() {
    }

    public static int readInt(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("[ERROR DE ENTRADA] Ingrese un número entero válido.");
            }
        }
    }

    public static int readIntInRange(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            int value = readInt(scanner, prompt);
            if (value >= min && value <= max) {
                return value;
            }
            System.out.println("[ERROR DE ENTRADA] Ingrese un número entre " + min + " y " + max + ".");
        }
    }

    public static int readPositiveInt(Scanner scanner, String prompt) {
        while (true) {
            int value = readInt(scanner, prompt);
            if (value > 0) {
                return value;
            }
            System.out.println("[ERROR DE ENTRADA] El valor debe ser un entero mayor que cero.");
        }
    }

    public static double readPositiveDouble(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim().replace(',', '.');
            try {
                double value = Double.parseDouble(input);
                if (value > 0.0 && !Double.isNaN(value) && !Double.isInfinite(value)) {
                    return value;
                }
                System.out.println("[ERROR DE ENTRADA] El monto debe ser mayor a $0.00.");
            } catch (NumberFormatException e) {
                System.out.println("[ERROR DE ENTRADA] Ingrese un valor decimal válido (ej. 15.50).");
            }
        }
    }

    public static String readRequiredText(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            if (!input.isEmpty()) {
                return input;
            }
            System.out.println("[ERROR DE ENTRADA] Este campo es obligatorio y no puede quedar vacío.");
        }
    }

    public static String readOptionalText(Scanner scanner, String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    public static String readValidEmail(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            if (isValidEmail(input)) {
                return input;
            }
            System.out.println("[ERROR DE ENTRADA] Ingrese un correo electrónico válido (ej. usuario@legalsync.ec).");
        }
    }

    public static LocalDate readDate(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                return parseDateStrict(input);
            } catch (ValidationException e) {
                System.out.println("[ERROR DE ENTRADA] " + e.getMessage());
            }
        }
    }

    public static boolean readYesNo(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim().toLowerCase();
            if ("s".equals(input) || "si".equals(input) || "sí".equals(input)
                    || "true".equals(input) || "y".equals(input) || "yes".equals(input)) {
                return true;
            }
            if ("n".equals(input) || "no".equals(input) || "false".equals(input)) {
                return false;
            }
            System.out.println("[ERROR DE ENTRADA] Responda con 's' (sí) o 'n' (no).");
        }
    }

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static LocalDate parseDateStrict(String rawDate) throws ValidationException {
        if (rawDate == null || rawDate.trim().isEmpty()) {
            throw new ValidationException("ERR-DATE", "La fecha es obligatoria en formato AAAA-MM-DD.");
        }
        try {
            return LocalDate.parse(rawDate.trim());
        } catch (DateTimeParseException e) {
            throw new ValidationException("ERR-DATE",
                    "Formato de fecha inválido: '" + rawDate + "'. Utilice AAAA-MM-DD (ej. 2026-11-20).");
        }
    }

    public static void requireNotBlank(String value, String fieldLabel) throws ValidationException {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException("ERR-REQUIRED-FIELD",
                    "El campo '" + fieldLabel + "' es obligatorio y no puede quedar vacío.");
        }
    }

    public static void requireValidEmail(String email) throws ValidationException {
        if (!isValidEmail(email)) {
            throw new ValidationException("ERR-INVALID-EMAIL",
                    "Correo electrónico inválido: '" + (email != null ? email : "") + "'.");
        }
    }
}
