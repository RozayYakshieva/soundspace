package com.soundspace.playlist;

import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.CodePointLength;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.regex.Pattern;

record CreatePlaylistRequest(
        @NotNull(message = CreatePlaylistRequest.NAME_REQUIRED)
        @CodePointLength(max = 100, message = "Название не должно превышать 100 символов")
        @jakarta.validation.constraints.Pattern(regexp = "[^\\x00\\p{Cs}]*", message = "Укажите корректное название плейлиста")
        @JsonDeserialize(using = CreatePlaylistRequest.NameDeserializer.class)
        String name
) {
    static final String NAME_REQUIRED = "Укажите название плейлиста";
    private static final Pattern WHITESPACE_ONLY = Pattern.compile("[\\p{javaWhitespace}\\p{IsWhite_Space}]*");

    CreatePlaylistRequest {
        if (name != null && WHITESPACE_ONLY.matcher(name).matches()) {
            name = null;
        }
    }

    static final class NameDeserializer extends ValueDeserializer<String> {
        @Override
        public String deserialize(JsonParser parser, DeserializationContext context) {
            if (!parser.hasToken(JsonToken.VALUE_STRING)) {
                return context.reportInputMismatch(String.class, "Playlist name must be a JSON string");
            }
            return parser.getString();
        }
    }
}
