package com.soundspace.playlist;

import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.CodePointLength;

import java.util.regex.Pattern;

record CreatePlaylistRequest(
        @NotNull(message = "Укажите название плейлиста")
        @CodePointLength(max = 100, message = "Название не должно превышать 100 символов")
        @jakarta.validation.constraints.Pattern(regexp = "[^\\x00\\p{Cs}]*", message = "Укажите корректное название плейлиста")
        String name
) {
    private static final Pattern WHITESPACE_ONLY = Pattern.compile("[\\p{javaWhitespace}\\p{IsWhite_Space}]*");

    CreatePlaylistRequest {
        if (name != null && WHITESPACE_ONLY.matcher(name).matches()) {
            name = null;
        }
    }
}
