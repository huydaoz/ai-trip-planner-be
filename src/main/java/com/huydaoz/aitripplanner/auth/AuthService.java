package com.huydaoz.aitripplanner.auth;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.user.UserEntity;
import com.huydaoz.aitripplanner.user.UserRepository;
import io.jsonwebtoken.JwtException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtTokenService jwtTokenService
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        validateBcryptPasswordLength(request.password());

        Instant now = Instant.now();
        UserEntity user = userRepository.save(new UserEntity(
                UUID.randomUUID(),
                email,
                passwordEncoder.encode(request.password()),
                request.displayName().trim(),
                now,
                now
        ));
        return createSession(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        validateBcryptPasswordLength(request.password());
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password()));
        } catch (BadCredentialsException exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        AppUserDetails principal = (AppUserDetails) authentication.getPrincipal();
        UserEntity user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new UsernameNotFoundException("User no longer exists"));
        return createSession(user);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        ParsedToken parsedToken;
        try {
            parsedToken = jwtTokenService.parseRefreshToken(rawRefreshToken);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired");
        }

        RefreshTokenEntity storedToken = refreshTokenRepository.findByIdForUpdate(parsedToken.tokenId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired"));

        Instant now = Instant.now();
        boolean hashMatches = TokenHash.sha256(rawRefreshToken).equals(storedToken.getTokenHash());
        if (!hashMatches
                || storedToken.getRevokedAt() != null
                || !storedToken.getExpiresAt().isAfter(now)
                || !storedToken.getUser().getId().equals(parsedToken.userId())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired");
        }

        storedToken.revoke(now);
        return createSession(storedToken.getUser());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenRepository.findByTokenHash(TokenHash.sha256(rawRefreshToken))
                .filter(token -> token.getRevokedAt() == null)
                .ifPresent(token -> token.revoke(Instant.now()));
    }

    @Transactional(readOnly = true)
    public AuthUserResponse currentUser(UUID userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        return new AuthUserResponse(user.getId(), user.getEmail(), user.getDisplayName());
    }

    private AuthResponse createSession(UserEntity user) {
        IssuedToken accessToken = jwtTokenService.createAccessToken(user.getId());
        UUID refreshTokenId = UUID.randomUUID();
        IssuedToken refreshToken = jwtTokenService.createRefreshToken(user.getId(), refreshTokenId);
        Instant now = Instant.now();
        refreshTokenRepository.save(new RefreshTokenEntity(
                refreshTokenId,
                user,
                TokenHash.sha256(refreshToken.value()),
                refreshToken.expiresAt(),
                now
        ));

        return new AuthResponse(
                new AuthUserResponse(user.getId(), user.getEmail(), user.getDisplayName()),
                new TokenPairResponse(
                        "Bearer", accessToken.value(), accessToken.expiresAt(), refreshToken.value())
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void validateBcryptPasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Password must not exceed 72 UTF-8 bytes when using BCrypt"
            );
        }
    }
}
