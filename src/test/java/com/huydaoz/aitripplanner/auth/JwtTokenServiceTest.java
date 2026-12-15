package com.huydaoz.aitripplanner.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.jsonwebtoken.MalformedJwtException;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JwtTokenServiceTest {
    private JwtTokenService jwtTokenService;

    @BeforeEach
    void setUp() {
        String secret = Base64.getEncoder().encodeToString(new byte[32]);
        jwtTokenService = new JwtTokenService(secret, Duration.ofMinutes(15), Duration.ofDays(7));
    }

    @Test
    void parsesOnlyTheExpectedTokenUse() {
        UUID userId = UUID.randomUUID();
        UUID refreshId = UUID.randomUUID();
        String accessToken = jwtTokenService.createAccessToken(userId).value();
        String refreshToken = jwtTokenService.createRefreshToken(userId, refreshId).value();

        assertEquals(userId, jwtTokenService.parseAccessToken(accessToken).userId());
        assertEquals(refreshId, jwtTokenService.parseRefreshToken(refreshToken).tokenId());
        assertThrows(MalformedJwtException.class,
                () -> jwtTokenService.parseRefreshToken(accessToken));
        assertThrows(MalformedJwtException.class,
                () -> jwtTokenService.parseAccessToken(refreshToken));
    }
}
