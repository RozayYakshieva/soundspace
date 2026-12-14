package com.soundspace.common;

public class InvalidImageException extends RuntimeException {

    public static final String INVALID_FORMAT_OR_SIZE = "Неподдерживаемый формат или размер изображения";

    public enum Reason { MISSING, EMPTY, UNSUPPORTED_FORMAT, TOO_LARGE }

    private final Reason reason;

    public InvalidImageException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
