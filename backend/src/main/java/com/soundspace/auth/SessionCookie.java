package com.soundspace.auth;

import org.springframework.core.env.Environment;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
class SessionCookie {
    static final String NAME = "SOUNDSPACE_SESSION";

    private final boolean secure;

    SessionCookie(Environment environment) {
        secure = environment.matchesProfiles("production");
    }

    ResponseCookie issue(String token) {
        return cookie(token, SessionService.LIFETIME);
    }

    ResponseCookie clear() {
        return cookie("", Duration.ZERO);
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .sameSite("Lax")
                .path("/")
                .secure(secure)
                .maxAge(maxAge)
                .build();
    }
}
