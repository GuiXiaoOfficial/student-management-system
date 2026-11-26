package edu.nuist.sms.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {
    @Test
    void hashesWithIndependentSaltsAndVerifiesThroughBcrypt() {
        char[] secret = "验收-password-123".toCharArray();
        String hash = PasswordHasher.hash(secret);
        assertEquals(60, hash.length());
        assertTrue(hash.startsWith("$2a$12$"));
        assertNotEquals(hash, PasswordHasher.hash(secret));
        assertTrue(PasswordHasher.verify(secret, hash));
        assertFalse(PasswordHasher.verify("wrong-password-123".toCharArray(), hash));
    }

    @Test
    void respectsBcryptByteLimitWithoutSilentlyTruncatingUnicode() {
        char[] maximum = "字".repeat(24).toCharArray();
        char[] tooLong = "字".repeat(25).toCharArray();
        assertTrue(PasswordHasher.meetsPolicy(maximum));
        assertFalse(PasswordHasher.meetsPolicy(tooLong));
        assertFalse(PasswordHasher.verify(tooLong, PasswordHasher.hash(maximum)));
    }

    @Test
    void rejectsWeakNewPasswordsAndInvalidHashFormats() {
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash("short".toCharArray()));
        assertFalse(PasswordHasher.meetsPolicy(" ".repeat(12).toCharArray()));
        assertFalse(PasswordHasher.verify("valid-looking-password".toCharArray(), "invalid hash"));
    }

    @Test
    void acceptsExistingCorrectedBcryptMarkers() {
        char[] secret = "已有-credential-345".toCharArray();
        String hash = PasswordHasher.hash(secret);
        assertTrue(PasswordHasher.verify(secret, "$2b" + hash.substring(3)));
        assertTrue(PasswordHasher.verify(secret, "$2y" + hash.substring(3)));
    }
}
