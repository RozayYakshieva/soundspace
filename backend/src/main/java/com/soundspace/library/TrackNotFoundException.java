package com.soundspace.library;

import com.soundspace.common.NotFoundException;

public class TrackNotFoundException extends NotFoundException {

    public TrackNotFoundException() {
        super("track", "Track not found.");
    }
}
