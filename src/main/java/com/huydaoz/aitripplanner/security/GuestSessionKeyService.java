package com.huydaoz.aitripplanner.security;

import com.huydaoz.aitripplanner.api.ApiException;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class GuestSessionKeyService {
    private static final String SESSION_KEY_PATTERN = "[A-Za-z0-9_-]{43}";

    private final SecureRandom secureRandom = new SecureRandom();

    public String generate() {
        byte[] keyBytes = new byte[32];
        secureRandom.nextBytes(keyBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(keyBytes);
    }

    public void validate(String sessionKey) {
        if (sessionKey == null || !sessionKey.matches(SESSION_KEY_PATTERN)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "X-Session-Key has an invalid format");
        }
    }
}
