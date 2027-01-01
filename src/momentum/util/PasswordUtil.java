package momentum.util;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Salted password hashing with PBKDF2-HMAC-SHA256 from the standard Java Cryptography
 * Architecture (no external library).
 * <ul>
 *   <li>A new random 16-byte salt is made for every account with SecureRandom, so two
 *       users with the same password still get different hashes.</li>
 *   <li>PBKDF2 repeats the hash {@link #DEFAULT_ITERATIONS} times, which makes guessing
 *       passwords from a stolen users.csv slow.</li>
 *   <li>Only the salt and the hash are stored. The password itself is never written to disk.</li>
 *   <li>Hashes are compared with MessageDigest.isEqual, which takes the same time whether the
 *       first or the last byte differs.</li>
 * </ul>
 */
public final class PasswordUtil {

    /**
     * 600,000 rounds follows the OWASP Password Storage Cheat Sheet for PBKDF2-HMAC-SHA256
     * (about 0.3 s per sign-in on the development laptop; it runs off the Event Dispatch Thread).
     * Each account stores its own count, so raising this later does not lock older accounts out.
     */
    public static final int DEFAULT_ITERATIONS = 600_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    /** New random salt, Base64 encoded. */
    public static String generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /** PBKDF2 hash of the password with the given salt, Base64 encoded. */
    public static String hash(char[] password, String saltBase64, int iterations) {
        byte[] salt = Base64.getDecoder().decode(saltBase64);
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return Base64.getEncoder().encodeToString(factory.generateSecret(spec).getEncoded());
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            // every Java 8+ runtime ships PBKDF2WithHmacSHA256, so this means a broken JRE
            throw new IllegalStateException("Password hashing is not available on this Java runtime.", e);
        } finally {
            spec.clearPassword();
        }
    }

    /** True when the password produces the stored hash. */
    public static boolean verify(char[] password, String saltBase64, String expectedHashBase64, int iterations) {
        byte[] actual = Base64.getDecoder().decode(hash(password, saltBase64, iterations));
        byte[] expected = Base64.getDecoder().decode(expectedHashBase64);
        return MessageDigest.isEqual(actual, expected);
    }

    /** Overwrites a password array so it does not linger in memory. */
    public static void wipe(char[] password) {
        if (password != null) {
            Arrays.fill(password, '\0');
        }
    }
}
