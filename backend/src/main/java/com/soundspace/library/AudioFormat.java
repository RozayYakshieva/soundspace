package com.soundspace.library;

import java.util.Locale;
import java.util.Optional;

public enum AudioFormat {
    MP3, WAV;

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
