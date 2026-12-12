package com.soundspace.library;

/** Kind превращается в HTTP-код: 422, 415, 413. Field указывает поле формы. */
public class ValidationException extends RuntimeException {

    public enum Kind { INVALID_FIELD, UNSUPPORTED_FORMAT, FILE_TOO_LARGE }

    private final Kind kind;
    private final String field;

    public ValidationException(Kind kind, String field, String message) {
        super(message);
        this.kind = kind;
        this.field = field;
    }

    public Kind getKind() { return kind; }

    public String getField() { return field; }
}
