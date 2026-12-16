package com.soundspace.library;

import org.springframework.stereotype.Component;

import static com.soundspace.library.ValidationException.Kind.*;

@Component
public class TrackUploadValidator {

    static final int MAX_TITLE_LENGTH = 100;
    static final int MAX_AUTHOR_LENGTH = 50;
    static final long MAX_AUDIO_BYTES = 50L * 1024 * 1024;

    public ValidatedTrack validate(String title, String author, String filename, long fileSize) {
        String cleanTitle = clean(title);
        if (cleanTitle.isEmpty()) {
            throw new ValidationException(INVALID_FIELD, "title", "Enter a track title.");
        }
        if (length(cleanTitle) > MAX_TITLE_LENGTH) {
            throw new ValidationException(INVALID_FIELD, "title", "Track title must be 100 characters or fewer.");
        }

        String cleanAuthor = clean(author);
        if (cleanAuthor.isEmpty()) {
            throw new ValidationException(INVALID_FIELD, "author", "Enter the track author.");
        }
        if (length(cleanAuthor) > MAX_AUTHOR_LENGTH) {
            throw new ValidationException(INVALID_FIELD, "author", "Track author must be 50 characters or fewer.");
        }

        if (filename == null || filename.isBlank()) {
            throw new ValidationException(INVALID_FIELD, "audio", "Select an audio file.");
        }

        AudioFormat format = AudioFormat.fromFilename(filename)
                .orElseThrow(() -> new ValidationException(UNSUPPORTED_FORMAT, "audio", "Unsupported audio file format."));

        if (fileSize > MAX_AUDIO_BYTES) {
            throw new ValidationException(FILE_TOO_LARGE, "audio", "Audio file size exceeds 50 MB.");
        }
        if (fileSize <= 0) {
            throw new ValidationException(INVALID_FIELD, "audio", "The file is empty.");
        }

        return new ValidatedTrack(cleanTitle, cleanAuthor, format);
    }

    static String clean(String value) {
        if (value == null) {
            return "";
        }
        boolean blank = value.codePoints()
                .allMatch(cp -> Character.isWhitespace(cp) || Character.isSpaceChar(cp));
        return blank ? "" : value.strip();
    }

    static int length(String s) {
        return s.codePointCount(0, s.length());
    }
}
