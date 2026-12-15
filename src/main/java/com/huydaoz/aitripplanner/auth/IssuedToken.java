package com.huydaoz.aitripplanner.auth;

import java.time.Instant;

public record IssuedToken(String value, Instant expiresAt) {
}
