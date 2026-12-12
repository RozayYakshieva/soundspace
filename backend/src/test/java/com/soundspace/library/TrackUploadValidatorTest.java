package com.soundspace.library;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static com.soundspace.library.ValidationException.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class TrackUploadValidatorTest {

    private final TrackUploadValidator validator = new TrackUploadValidator();

    private ValidatedTrack validate(String title, String author, String filename, long size) {
        return validator.validate(title, author, filename, size);
    }

    private void assertRejected(ValidationException.Kind kind, String message, Runnable action) {
        ValidationException e = assertThrows(ValidationException.class, action::run);
        assertEquals(kind, e.getKind());
        assertEquals(message, e.getMessage());
    }

    @Test
    void validDataIsAcceptedAndTrimmed() {
        ValidatedTrack result = validate("  Song  ", " Artist ", "song.mp3", 1000);

        assertEquals("Song", result.title());
        assertEquals("Artist", result.author());
        assertEquals(AudioFormat.MP3, result.format());
    }

    // F_Library_4
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t", "\u00A0\u00A0", " \u00A0\t", "\u202F\u2007"})
    void blankTitleIsRejected(String title) {
        assertRejected(INVALID_FIELD, "Укажите название трека",
                () -> validate(title, "Artist", "a.mp3", 1000));
    }

    @Test
    void nonBreakingSpaceInsideTitleIsKept() {
        ValidatedTrack result = validate("Song\u00A0Name", "Artist", "a.mp3", 1000);

        assertEquals("Song\u00A0Name", result.title());
    }

    // F_Library_5: длина названия трека 100 / 101
    @Test
    void titleOf100CharsIsAccepted() {
        assertDoesNotThrow(() -> validate("a".repeat(100), "Artist", "a.mp3", 1000));
    }

    @Test
    void titleOf101CharsIsRejected() {
        assertRejected(INVALID_FIELD, "Название не должно превышать 100 символов",
                () -> validate("a".repeat(101), "Artist", "a.mp3", 1000));
    }

    // F_Library_6
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\u00A0\u00A0", " \u00A0\t", "\u202F\u2007"})
    void blankAuthorIsRejected(String author) {
        assertRejected(INVALID_FIELD, "Укажите автора трека",
                () -> validate("Song", author, "a.mp3", 1000));
    }

    // F_Library_7: длина имени автора 50 / 51
    @Test
    void authorOf50CharsIsAccepted() {
        assertDoesNotThrow(() -> validate("Song", "a".repeat(50), "a.mp3", 1000));
    }

    @Test
    void authorOf51CharsIsRejected() {
        assertRejected(INVALID_FIELD, "Имя автора не должно превышать 50 символов",
                () -> validate("Song", "a".repeat(51), "a.mp3", 1000));
    }

    // F_Library_1: допустимые форматы, регистр не важен
    @ParameterizedTest
    @ValueSource(strings = {"a.mp3", "a.MP3", "a.wav", "My.Song.WAV"})
    void supportedFormatsAreAccepted(String filename) {
        assertDoesNotThrow(() -> validate("Song", "Artist", filename, 1000));
    }

    // F_Library_2: недопустимые форматы
    @ParameterizedTest
    @ValueSource(strings = {"a.flac", "a.txt", "a", "a.mp3.exe"})
    void unsupportedFormatsAreRejected(String filename) {
        assertRejected(UNSUPPORTED_FORMAT, "Неподдерживаемый формат файла",
                () -> validate("Song", "Artist", filename, 1000));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void missingFileIsRejectedAsInvalidField(String filename) {
        assertRejected(INVALID_FIELD, "Выберите аудиофайл",
                () -> validate("Song", "Artist", filename, 0));
    }

    // F_Library_3: граничные значения размера файла
    @ParameterizedTest
    @ValueSource(longs = {1, 49_999_999L, 50_000_000L})
    void sizeWithinLimitIsAccepted(long size) {
        assertDoesNotThrow(() -> validate("Song", "Artist", "a.mp3", size));
    }

    @Test
    void sizeAboveLimitIsRejected() {
        assertRejected(FILE_TOO_LARGE, "Размер файла превышает 50 МБ",
                () -> validate("Song", "Artist", "a.mp3", 50_000_001L));
    }

    @Test
    void emptyFileIsRejected() {
        assertRejected(INVALID_FIELD, "Файл пуст",
                () -> validate("Song", "Artist", "a.mp3", 0));
    }
}
