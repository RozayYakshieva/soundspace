package com.soundspace.library;

import com.soundspace.common.ForbiddenException;

public class TrackAccessDeniedException extends ForbiddenException {

    public TrackAccessDeniedException() {
        super("track", "Нет доступа к треку");
    }
}
