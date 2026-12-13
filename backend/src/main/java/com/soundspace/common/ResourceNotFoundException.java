package com.soundspace.common;

public class ResourceNotFoundException extends RuntimeException {
    private final String field;

    public ResourceNotFoundException(String field, String message) {
        super(message);
        this.field = field;
    }

    String field() {
        return field;
    }
}
