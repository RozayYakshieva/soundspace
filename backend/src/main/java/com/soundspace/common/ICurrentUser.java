package com.soundspace.common;

import java.util.UUID;

public interface ICurrentUser {

    /** id пользователя из действующей сессии. */
    UUID userId();
}
