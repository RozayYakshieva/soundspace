package com.soundspace.common;

import com.soundspace.common.InvalidImageException.Reason;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ImageValidatorTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0};

    private final ImageValidator validator = new ImageValidator();

    private void assertRejected(Reason reason, Runnable action) {
        InvalidImageException e = assertThrows(InvalidImageException.class, action::run);
        assertEquals(reason, e.getReason());
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.png", "A.PNG", "my.cover.png"})
    void pngIsAccepted(String filename) {
        assertEquals(ImageFormat.PNG, validator.validate(filename, 1000, PNG));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.jpg", "a.JPG", "a.jpeg"})
    void jpegIsAccepted(String filename) {
        assertEquals(ImageFormat.JPG, validator.validate(filename, 1000, JPEG));
    }

    // недопустимые расширения
    @ParameterizedTest
    @ValueSource(strings = {"a.gif", "a.webp", "a.txt", "a", "a.png.exe"})
    void unsupportedExtensionIsRejected(String filename) {
        assertRejected(Reason.UNSUPPORTED_FORMAT, () -> validator.validate(filename, 1000, PNG));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void missingFilenameIsRejected(String filename) {
        assertRejected(Reason.MISSING, () -> validator.validate(filename, 0, new byte[0]));
    }

    // Граничные значения размера: 10 МБ = 10 000 000 байт
    @ParameterizedTest
    @ValueSource(longs = {1, 9_999_999L, 10_000_000L})
    void sizeWithinLimitIsAccepted(long size) {
        assertDoesNotThrow(() -> validator.validate("a.png", size, PNG));
    }

    @Test
    void sizeAboveLimitIsRejected() {
        assertRejected(Reason.TOO_LARGE, () -> validator.validate("a.png", 10_000_001L, PNG));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void emptyFileIsRejected(long size) {
        assertRejected(Reason.EMPTY, () -> validator.validate("a.png", size, PNG));
    }

    // Расширение верное, а внутри не то
    @Test
    void contentThatDoesNotMatchExtensionIsRejected() {
        assertRejected(Reason.UNSUPPORTED_FORMAT, () -> validator.validate("a.png", 1000, JPEG));
        assertRejected(Reason.UNSUPPORTED_FORMAT, () -> validator.validate("a.jpg", 1000, PNG));
        assertRejected(Reason.UNSUPPORTED_FORMAT,
                () -> validator.validate("a.png", 1000, "not an image".getBytes()));
    }

    @Test
    void tooShortOrMissingHeaderIsRejected() {
        assertRejected(Reason.UNSUPPORTED_FORMAT,
                () -> validator.validate("a.png", 1000, new byte[]{(byte) 0x89, 'P'}));
        assertRejected(Reason.UNSUPPORTED_FORMAT, () -> validator.validate("a.png", 1000, new byte[0]));
        assertRejected(Reason.UNSUPPORTED_FORMAT, () -> validator.validate("a.png", 1000, null));
    }

    // Расширение проверяется раньше размера, размер раньше содержимого
    @Test
    void checksAreAppliedInDocumentedOrder() {
        assertRejected(Reason.UNSUPPORTED_FORMAT, () -> validator.validate("a.gif", 20_000_000L, PNG));
        assertRejected(Reason.TOO_LARGE, () -> validator.validate("a.png", 10_000_001L, new byte[0]));
    }
}
