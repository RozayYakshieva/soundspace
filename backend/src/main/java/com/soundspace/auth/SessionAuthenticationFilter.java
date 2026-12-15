package com.soundspace.auth;

import com.soundspace.logging.OperationLogContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

class SessionAuthenticationFilter extends OncePerRequestFilter {
    private final SessionService sessions;
    private final RequestMatcher protectedApi;

    SessionAuthenticationFilter(SessionService sessions, RequestMatcher protectedApi) {
        this.sessions = sessions;
        this.protectedApi = protectedApi;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !protectedApi.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = sessionToken(request.getCookies());
        if (token != null && !token.isBlank()) {
            sessions.authenticate(token).ifPresent(session -> {
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(session, null, List.of()));
                SecurityContextHolder.setContext(context);
                OperationLogContext.identifyUser(request, session.userId());
            });
        }
        chain.doFilter(request, response);
    }

    private static String sessionToken(Cookie[] cookies) {
        if (cookies == null) {
            return null;
        }
        String token = null;
        for (Cookie cookie : cookies) {
            if (SessionCookie.NAME.equals(cookie.getName())) {
                if (token != null) {
                    return null;
                }
                token = cookie.getValue();
            }
        }
        return token;
    }
}
