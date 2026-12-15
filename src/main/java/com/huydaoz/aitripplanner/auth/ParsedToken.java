package com.huydaoz.aitripplanner.auth;

import java.time.Instant;
import java.util.UUID;

public record ParsedToken(UUID userId, UUID tokenId, Instant expiresAt) {
}
