package com.soundspace.library;

import org.springframework.stereotype.Component;

import static com.soundspace.library.ValidationException.Kind.INVALID_FIELD;

@Component
public class TrackMetadataValidator {

    static final int MAX_GENRE_LENGTH = 50;
    static final int MAX_ALBUM_TITLE_LENGTH = 50;

    public String genre(String value) {
        String clean = TrackUploadValidator.clean(value);
        if (TrackUploadValidator.length(clean) > MAX_GENRE_LENGTH) {
            throw new ValidationException(INVALID_FIELD, "genre", "Жанр не должен превышать 50 символов");
        }
        return clean.isEmpty() ? null : clean;
    }

    public String albumTitle(String value) {
        String clean = TrackUploadValidator.clean(value);
        if (TrackUploadValidator.length(clean) > MAX_ALBUM_TITLE_LENGTH) {
            throw new ValidationException(INVALID_FIELD, "album_title",
                    "Название альбома не должно превышать 50 символов");
        }
        return clean.isEmpty() ? null : clean;
    }
}
