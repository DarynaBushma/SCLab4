package org.example.sclab4;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.example.sclab4.controller.HealthController;
import org.example.sclab4.security.AuthenticatedUser;
import org.example.sclab4.security.JwtService;
import org.example.sclab4.security.PasswordService;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

class AuthAndClockUnitTest {

    @Test
    void argon2HashesAndVerifiesPasswordsCorrectly() {
        PasswordService passwordService = new PasswordService();
        String hash = passwordService.hashPassword("SecretPass123!");

        assertTrue(hash.startsWith("$argon2id$"));
        assertTrue(passwordService.verifyPassword("SecretPass123!", hash));
        assertFalse(passwordService.verifyPassword("WrongPass", hash));
    }

    @Test
    void jwtServiceEncodesAndDecodesUserAndRoles() {
        JwtService jwtService = new JwtService("unit-test-secret-key-32-characters", 3600);
        String token = jwtService.generateAccessToken(42L, "daryna", List.of("user"));

        AuthenticatedUser parsed = jwtService.parseAccessToken(token);
        assertEquals(42L, parsed.userId());
        assertEquals("daryna", parsed.username());
        assertEquals(List.of("user"), parsed.roles());
    }

    @Test
    void livenessUsesFrozenUtcClockTimestamp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-10-05T12:00:00Z"), ZoneOffset.UTC);
        HealthController controller = new HealthController(null, fixedClock);

        ResponseEntity<Map<String, String>> response = controller.livenessCheck();
        assertEquals("alive", response.getBody().get("status"));
        assertEquals("2026-10-05T12:00:00Z", response.getBody().get("timestamp"));
    }
}
