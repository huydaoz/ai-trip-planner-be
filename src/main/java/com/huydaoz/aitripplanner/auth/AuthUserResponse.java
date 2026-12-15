package com.huydaoz.aitripplanner.auth;

import java.util.UUID;

public record AuthUserResponse(UUID id, String email, String displayName) {
}
