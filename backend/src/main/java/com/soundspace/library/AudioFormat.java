package com.soundspace.library;

import java.util.Locale;
import java.util.Optional;

public enum AudioFormat {
    MP3("audio/mpeg"),
    WAV("audio/wav");

    private final String mimeType;

    AudioFormat(String mimeType) {
        this.mimeType = mimeType;
    }

    public String mimeType() {
        return mimeType;
    }

    public static Optional<AudioFormat> fromFilename(String filename) {
        if (filename == null) {
            return Optional.empty();
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0) {
            return Optional.empty();
        }
        return switch (filename.substring(dot + 1).toLowerCase(Locale.ROOT)) {
            case "mp3" -> Optional.of(MP3);
            case "wav" -> Optional.of(WAV);
            default -> Optional.empty();
        };
    }
}
