package com.soundspace.common.stub;

import com.soundspace.common.ICurrentUser;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

/** профиль dev: пользователь берётся из заголовка X-User-Id без проверки */
@Component
@Profile("dev")
class HeaderCurrentUser implements ICurrentUser {
    @Override
    public UUID userId() {
        var attributes = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
        String header = attributes.getRequest().getHeader("X-User-Id");
        try {
            return UUID.fromString(header);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new AuthenticationRequiredException();
        }
    }
}
