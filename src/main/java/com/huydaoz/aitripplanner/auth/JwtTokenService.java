package com.huydaoz.aitripplanner.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
    private static final String TOKEN_USE_CLAIM = "token_use";
    private static final String ACCESS_TOKEN_USE = "access";
    private static final String REFRESH_TOKEN_USE = "refresh";

    private final SecretKey signingKey;
    private final Duration accessTokenTtl;
    private final Duration refreshTokenTtl;

    public JwtTokenService(
            @Value("${app.jwt.secret}") String base64Secret,
            @Value("${app.jwt.access-token-ttl}") Duration accessTokenTtl,
            @Value("${app.jwt.refresh-token-ttl}") Duration refreshTokenTtl
    ) {
        byte[] keyBytes = Decoders.BASE64.decode(base64Secret);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must decode to at least 32 bytes");
        }
        if (accessTokenTtl.isZero() || accessTokenTtl.isNegative()
                || refreshTokenTtl.isZero() || refreshTokenTtl.isNegative()) {
            throw new IllegalArgumentException("JWT token lifetimes must be positive");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.accessTokenTtl = accessTokenTtl;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    public IssuedToken createAccessToken(UUID userId) {
        Instant now = Instant.now();
        return createToken(userId, UUID.randomUUID(), ACCESS_TOKEN_USE, now, accessTokenTtl);
    }

    public IssuedToken createRefreshToken(UUID userId, UUID tokenId) {
        Instant now = Instant.now();
        return createToken(userId, tokenId, REFRESH_TOKEN_USE, now, refreshTokenTtl);
    }

    public ParsedToken parseAccessToken(String token) {
        return parseToken(token, ACCESS_TOKEN_USE);
    }

    public ParsedToken parseRefreshToken(String token) {
        return parseToken(token, REFRESH_TOKEN_USE);
    }

    private IssuedToken createToken(
            UUID userId,
            UUID tokenId,
            String tokenUse,
            Instant issuedAt,
            Duration ttl
    ) {
        Instant expiresAt = issuedAt.plus(ttl);
        String value = Jwts.builder()
                .subject(userId.toString())
                .id(tokenId.toString())
                .claim(TOKEN_USE_CLAIM, tokenUse)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey)
                .compact();
        return new IssuedToken(value, expiresAt);
    }

    private ParsedToken parseToken(String token, String expectedUse) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        if (!expectedUse.equals(claims.get(TOKEN_USE_CLAIM, String.class))) {
            throw new MalformedJwtException("Unexpected token type");
        }

        try {
            return new ParsedToken(
                    UUID.fromString(claims.getSubject()),
                    UUID.fromString(claims.getId()),
                    claims.getExpiration().toInstant()
            );
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new MalformedJwtException("Token identifiers are invalid", exception);
        }
    }
}
