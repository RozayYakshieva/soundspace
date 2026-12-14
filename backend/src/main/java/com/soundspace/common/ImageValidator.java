package com.soundspace.common;

import com.soundspace.common.InvalidImageException.Reason;
import org.springframework.stereotype.Component;

@Component
public class ImageValidator {

    public static final long MAX_IMAGE_BYTES = 10_000_000L;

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
