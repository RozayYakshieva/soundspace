package com.soundspace.library;

/** Kind потом превращается в HTTP-код: 422, 415, 413. */
public class ValidationException extends RuntimeException {

    public enum Kind { INVALID_FIELD, UNSUPPORTED_FORMAT, FILE_TOO_LARGE }

    private final Kind kind;

    public ValidationException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public Kind getKind() {
        return kind;
    }
}
