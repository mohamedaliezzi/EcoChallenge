package com.ecochallenge;

import com.ecochallenge.security.JwtUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SecurityUnitTest {

    @Test
    void weakOrMissingSecretIsRejected() {
        assertThrows(IllegalStateException.class, () -> new JwtUtil(null, 1000));
        assertThrows(IllegalStateException.class, () -> new JwtUtil("", 1000));
        assertThrows(IllegalStateException.class, () -> new JwtUtil("   ", 1000));
        assertThrows(IllegalStateException.class, () -> new JwtUtil("too-short-secret", 1000));
    }

    @Test
    void tokenRoundTripAndTamperDetection() {
        String secret = "unit-test-secret-key-with-at-least-32-chars";
        JwtUtil util = new JwtUtil(secret, 60_000);
        String token = util.generateToken("user@example.com");
        assertTrue(util.isValid(token));
        assertEquals("user@example.com", util.extractEmail(token));
        assertFalse(util.isValid(token + "tampered"));
        assertFalse(util.isValid("not-a-jwt"));
    }

    @Test
    void expiredTokenIsInvalid() throws InterruptedException {
        JwtUtil util = new JwtUtil("unit-test-secret-key-with-at-least-32-chars", 1);
        String token = util.generateToken("user@example.com");
        Thread.sleep(20);
        assertFalse(util.isValid(token));
    }
}
