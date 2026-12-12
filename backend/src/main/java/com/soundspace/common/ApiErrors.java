package com.soundspace.common;

import java.util.Map;

public record ApiErrors(Map<String, String> errors) {

    public static ApiErrors of(String field, String message) {
        return new ApiErrors(Map.of(field, message));
    }
}
