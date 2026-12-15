package com.soundspace.common;

import com.soundspace.common.InvalidImageException.Reason;
import com.soundspace.storage.StorageException;
import org.springframework.stereotype.Component;

import java.io.BufferedInputStream;
import java.io.IOException;

@Component
public class ImageValidator {

    public static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    private static final int IMAGE_HEAD_BYTES = 8;

    public static byte[] peekHeader(BufferedInputStream image) {
        try {
            image.mark(IMAGE_HEAD_BYTES);
            byte[] head = image.readNBytes(IMAGE_HEAD_BYTES);
            image.reset();
            return head;
        } catch (IOException e) {
            throw new StorageException("Не удалось прочитать изображение", e);
        }
    }

    public ImageFormat validate(String filename, long fileSize, byte[] head) {
        if (filename == null || filename.isBlank()) {
            throw new InvalidImageException(Reason.MISSING);
        }
        ImageFormat format = ImageFormat.fromFilename(filename)
                .orElseThrow(() -> new InvalidImageException(Reason.UNSUPPORTED_FORMAT));
        if (fileSize > MAX_IMAGE_BYTES) {
            throw new InvalidImageException(Reason.TOO_LARGE);
        }
        if (fileSize <= 0) {
            throw new InvalidImageException(Reason.EMPTY);
        }
        if (!format.matches(head)) {
            throw new InvalidImageException(Reason.UNSUPPORTED_FORMAT);
        }
        return format;
    }
}
