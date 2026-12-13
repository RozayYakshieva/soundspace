package com.soundspace.library;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class TrackMetadataValidatorTest {

    private final TrackMetadataValidator validator = new TrackMetadataValidator();

    @Test
    void valuesAreTrimmed() {
        assertEquals("Rock", validator.genre("  Rock  "));
        assertEquals("Album", validator.albumTitle("  Album  "));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\u00A0\u00A0", "\u202F\u2007"})
    void blankValueMeansClearTheField(String value) {
        assertNull(validator.genre(value));
        assertNull(validator.albumTitle(value));
    }

    // F_Library_17: длина жанра 50 / 51
    @Test
    void genreOf50CharsIsAccepted() {
        assertEquals("a".repeat(50), validator.genre("a".repeat(50)));
    }

    @Test
    void genreOf51CharsIsRejected() {
        ValidationException e = assertThrows(ValidationException.class, () -> validator.genre("a".repeat(51)));

        assertEquals(ValidationException.Kind.INVALID_FIELD, e.getKind());
        assertEquals("genre", e.getField());
        assertEquals("Жанр не должен превышать 50 символов", e.getMessage());
    }

    // F_Library_19: длина названия альбома 50 / 51
    @Test
    void albumTitleOf50CharsIsAccepted() {
        assertEquals("a".repeat(50), validator.albumTitle("a".repeat(50)));
    }

    @Test
    void albumTitleOf51CharsIsRejected() {
        ValidationException e = assertThrows(ValidationException.class, () -> validator.albumTitle("a".repeat(51)));

        assertEquals(ValidationException.Kind.INVALID_FIELD, e.getKind());
        assertEquals("album_title", e.getField());
        assertEquals("Название альбома не должно превышать 50 символов", e.getMessage());
    }
}
