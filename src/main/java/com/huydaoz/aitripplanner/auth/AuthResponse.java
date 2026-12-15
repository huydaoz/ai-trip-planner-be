package com.huydaoz.aitripplanner.auth;

public record AuthResponse(AuthUserResponse user, TokenPairResponse tokens) {
}
