package momentum.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import momentum.TestSpec;

class PasswordUtilTest {

    private static final int FAST = 1_000; // fewer iterations keep the test quick

    @Test
    @DisplayName("TC-PWD-01 The correct password verifies; a wrong one does not")
    @TestSpec(input = "Hash of 'secret123'; verify 'secret123' and 'secret124'",
            expected = "true; false")
    void verify() {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hash("secret123".toCharArray(), salt, FAST);
        assertTrue(PasswordUtil.verify("secret123".toCharArray(), salt, hash, FAST));
        assertFalse(PasswordUtil.verify("secret124".toCharArray(), salt, hash, FAST));
    }

    @Test
    @DisplayName("TC-PWD-02 The same password with different salts gives different hashes")
    @TestSpec(input = "'secret123' hashed with two new salts",
            expected = "Different salts and different hashes")
    void saltsDiffer() {
        String saltA = PasswordUtil.generateSalt();
        String saltB = PasswordUtil.generateSalt();
        assertNotEquals(saltA, saltB);
        assertNotEquals(PasswordUtil.hash("secret123".toCharArray(), saltA, FAST),
                PasswordUtil.hash("secret123".toCharArray(), saltB, FAST));
    }

    @Test
    @DisplayName("TC-PWD-03 The stored hash never contains the plain-text password")
    @TestSpec(input = "Hash of 'secret123'",
            expected = "The hash text does not contain the password")
    void noPlainText() {
        String hash = PasswordUtil.hash("secret123".toCharArray(), PasswordUtil.generateSalt(), FAST);
        assertFalse(hash.contains("secret123"));
    }
}
