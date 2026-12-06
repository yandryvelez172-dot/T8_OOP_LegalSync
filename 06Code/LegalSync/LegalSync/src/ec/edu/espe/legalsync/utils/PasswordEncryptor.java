package ec.edu.espe.legalsync.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * Cryptographic utility providing SHA-256 password hashing (64-character
 * lowercase hexadecimal format), verification, and hash format detection
 * without external libraries (SRS FR-002).
 *
 * @author CodeLex Team, ESPE
 */
public final class PasswordEncryptor {

    public static final String ALGORITHM = "SHA-256";
    public static final int SHA256_HEX_LENGTH = 64;

    private PasswordEncryptor() {
    }

    /**
     * Encrypts a plain-text password using SHA-256 into a 64-character
     * lowercase hexadecimal digest. Idempotent: if the provided value is
     * already a valid 64-character SHA-256 hexadecimal hash, it is returned
     * normalized in lowercase without re-hashing.
     *
     * @param plainPassword plain-text password (or existing SHA-256 hex hash)
     * @return 64-character lowercase SHA-256 hexadecimal hash
     * @throws IllegalArgumentException if {@code plainPassword} is {@code null}
     */
    public static String encrypt(String plainPassword) {
        if (plainPassword == null) {
            throw new IllegalArgumentException("Password cannot be null.");
        }
        String candidate = plainPassword.trim();
        if (isEncrypted(candidate)) {
            return candidate.toLowerCase(Locale.ROOT);
        }
        return computeSha256Hex(plainPassword);
    }

    /**
     * Verifies whether a plain-text password matches a stored password
     * (either a 64-character SHA-256 hexadecimal hash or a legacy unmigrated
     * plain-text value).
     *
     * @param plainPassword candidate plain-text password entered by the user
     * @param storedPassword persisted password hash (or legacy value)
     * @return {@code true} if the credentials match; {@code false} otherwise
     */
    public static boolean matches(String plainPassword, String storedPassword) {
        if (plainPassword == null || storedPassword == null || storedPassword.isEmpty()) {
            return false;
        }
        String trimmedStored = storedPassword.trim();
        if (isEncrypted(trimmedStored)) {
            String candidateHash = computeSha256Hex(plainPassword);
            return MessageDigest.isEqual(
                    candidateHash.getBytes(StandardCharsets.UTF_8),
                    trimmedStored.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)
            );
        }
        return storedPassword.equals(plainPassword);
    }

    /**
     * Determines whether the given string is already formatted as a valid
     * 64-character hexadecimal SHA-256 digest.
     *
     * @param value string to inspect
     * @return {@code true} if {@code value} has 64 hexadecimal characters
     */
    public static boolean isEncrypted(String value) {
        if (value == null) {
            return false;
        }
        String trimmed = value.trim();
        if (trimmed.length() != SHA256_HEX_LENGTH) {
            return false;
        }
        for (int i = 0; i < SHA256_HEX_LENGTH; i++) {
            char ch = trimmed.charAt(i);
            boolean isHexDigit = (ch >= '0' && ch <= '9')
                    || (ch >= 'a' && ch <= 'f')
                    || (ch >= 'A' && ch <= 'F');
            if (!isHexDigit) {
                return false;
            }
        }
        return true;
    }

    private static String computeSha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(SHA256_HEX_LENGTH);
            for (byte b : hashBytes) {
                hex.append(String.format("%02x", b & 0xff));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm is not available in this JVM.", ex);
        }
    }
}
