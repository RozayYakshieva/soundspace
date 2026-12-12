package com.soundspace.common.stub;

import com.soundspace.common.ICurrentUser;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Временно: пока нет входа, все запросы без пользователя получают 401 */
@Component
@Profile("!dev")
class NoSessionCurrentUser implements ICurrentUser {
    @Override
    public UUID userId() {
        throw new AuthenticationRequiredException();
    }
}
