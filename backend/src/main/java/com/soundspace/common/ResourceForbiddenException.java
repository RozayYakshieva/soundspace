package com.soundspace.common;

public class ResourceForbiddenException extends RuntimeException {
    private final String field;

    public ResourceForbiddenException(String field, String message) {
        super(message);
        this.field = field;
    }

    String field() {
        return field;
    }
}
