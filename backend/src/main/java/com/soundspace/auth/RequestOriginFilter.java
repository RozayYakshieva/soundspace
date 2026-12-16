package com.soundspace.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.Set;

class RequestOriginFilter extends OncePerRequestFilter {
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    private final RequestMatcher api;
    private final Origin allowedOrigin;
    private final JsonMapper json;

    RequestOriginFilter(RequestMatcher api, String allowedOrigin, boolean production, JsonMapper json) {
        this.api = api;
        this.allowedOrigin = Origin.parse(allowedOrigin, false);
        this.json = json;
        if (this.allowedOrigin == null || (production && !this.allowedOrigin.scheme().equals("https"))) {
            throw new IllegalArgumentException("Configure soundspace.auth.allowed-origin as an HTTP(S) origin (HTTPS in production)");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return SAFE_METHODS.contains(request.getMethod()) || !api.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!allowedOrigin.equals(sourceOrigin(request))) {
            AuthErrors.auth("Request origin is not allowed.").write(response, HttpServletResponse.SC_FORBIDDEN, json);
            return;
        }
        chain.doFilter(request, response);
    }

    private static Origin sourceOrigin(HttpServletRequest request) {
        var origins = request.getHeaders(HttpHeaders.ORIGIN);
        if (origins.hasMoreElements()) {
            String origin = origins.nextElement();
            return origins.hasMoreElements() ? null : Origin.parse(origin, false);
        }

        var referers = request.getHeaders(HttpHeaders.REFERER);
        if (!referers.hasMoreElements()) {
            return null;
        }
        String referer = referers.nextElement();
        return referers.hasMoreElements() ? null : Origin.parse(referer, true);
    }

    private record Origin(String scheme, String host, int port) {
        private static Origin parse(String value, boolean referer) {
            URI uri;
            try {
                uri = URI.create(value);
            } catch (IllegalArgumentException exception) {
                return null;
            }

            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || uri.getRawUserInfo() != null || uri.getRawFragment() != null
                    || uri.getRawAuthority().endsWith(":") || uri.getPort() > 65535) {
                return null;
            }
            if (!referer && (!uri.getRawPath().isEmpty() || uri.getRawQuery() != null)) {
                return null;
            }

            scheme = scheme.toLowerCase(Locale.ROOT);
            int defaultPort = switch (scheme) {
                case "http" -> 80;
                case "https" -> 443;
                default -> -1;
            };
            if (defaultPort == -1) {
                return null;
            }
            int port = uri.getPort() == -1 ? defaultPort : uri.getPort();
            return new Origin(scheme, host.toLowerCase(Locale.ROOT), port);
        }
    }
}
