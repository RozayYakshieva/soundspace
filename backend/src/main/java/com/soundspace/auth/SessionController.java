package com.soundspace.auth;

import com.soundspace.logging.OperationLogContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SessionController {
    private final SessionService sessions;
    private final SessionCookie cookie;

    SessionController(SessionService sessions, SessionCookie cookie) {
        this.sessions = sessions;
        this.cookie = cookie;
    }

    @PostMapping("/api/v1/auth/login")
    ResponseEntity<?> login(@RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        var session = sessions.login(request.email(), request.password(),
                userId -> OperationLogContext.identifyUser(servletRequest, userId));
        if (session.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(AuthErrors.auth("Неверный адрес электронной почты или пароль"));
        }
        var issued = session.get();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie.issue(issued.token()).toString()).build();
    }

    @GetMapping("/api/v1/auth/session")
    ResponseEntity<?> currentSession(@AuthenticationPrincipal SessionService.AuthenticatedSession session) {
        return sessions.currentSession(session)
                .<ResponseEntity<?>>map(current -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(current))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(AuthErrors.auth("Требуется вход в систему")));
    }

    @PostMapping("/api/v1/auth/logout")
    ResponseEntity<Void> logout(@AuthenticationPrincipal SessionService.AuthenticatedSession session) {
        sessions.logout(session);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie.clear().toString()).build();
    }

    record LoginRequest(String email, String password) {
    }
}
