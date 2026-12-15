package com.huydaoz.aitripplanner.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.user.UserEntity;
import com.huydaoz.aitripplanner.user.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {
    private RefreshTokenRepository refreshTokenRepository;
    private JwtTokenService jwtTokenService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        UserRepository userRepository = mock(UserRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
        String secret = Base64.getEncoder().encodeToString(new byte[32]);
        jwtTokenService = new JwtTokenService(secret, Duration.ofMinutes(15), Duration.ofDays(7));
        authService = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                authenticationManager,
                jwtTokenService
        );
    }

    @Test
    void refreshRotatesTokenAndRevokesThePreviousOne() {
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        UserEntity user = new UserEntity(
                userId, "huy@example.com", "hash", "Huy", Instant.now(), Instant.now());
        String oldToken = jwtTokenService.createRefreshToken(userId, tokenId).value();
        RefreshTokenEntity storedToken = new RefreshTokenEntity(
                tokenId,
                user,
                TokenHash.sha256(oldToken),
                Instant.now().plus(Duration.ofDays(7)),
                Instant.now()
        );
        when(refreshTokenRepository.findByIdForUpdate(tokenId)).thenReturn(Optional.of(storedToken));

        AuthResponse response = authService.refresh(oldToken);

        assertNotNull(storedToken.getRevokedAt());
        assertEquals(userId, jwtTokenService.parseRefreshToken(response.tokens().refreshToken()).userId());
        verify(refreshTokenRepository).save(any(RefreshTokenEntity.class));
    }

    @Test
    void refreshRejectsReuseOfRevokedToken() {
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        UserEntity user = new UserEntity(
                userId, "huy@example.com", "hash", "Huy", Instant.now(), Instant.now());
        String oldToken = jwtTokenService.createRefreshToken(userId, tokenId).value();
        RefreshTokenEntity storedToken = new RefreshTokenEntity(
                tokenId,
                user,
                TokenHash.sha256(oldToken),
                Instant.now().plus(Duration.ofDays(7)),
                Instant.now()
        );
        storedToken.revoke(Instant.now());
        when(refreshTokenRepository.findByIdForUpdate(tokenId)).thenReturn(Optional.of(storedToken));

        ApiException exception = assertThrows(ApiException.class, () -> authService.refresh(oldToken));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
        verify(refreshTokenRepository, never()).save(any(RefreshTokenEntity.class));
    }
}
