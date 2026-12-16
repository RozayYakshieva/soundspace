package com.soundspace.library;

import com.soundspace.common.ForbiddenException;

public class TrackAccessDeniedException extends ForbiddenException {

    public TrackAccessDeniedException() {
        super("track", "You do not have access to this track.");
    }
}
