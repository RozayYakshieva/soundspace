package com.soundspace.auth;

import com.soundspace.common.ICurrentUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
class SecurityContextCurrentUser implements ICurrentUser {
    @Override
    public UUID userId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof SessionService.AuthenticatedSession session) {
            return session.userId();
        }
        throw new IllegalStateException("No authenticated user");
    }
}
