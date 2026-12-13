package com.soundspace.playlist;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

record AddPlaylistTrackRequest(
        @JsonProperty("track_id")
        @NotNull(message = AddPlaylistTrackRequest.TRACK_REQUIRED)
        @Pattern(regexp = "[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}",
                message = "Укажите корректный идентификатор трека")
        String trackId
) {
    static final String TRACK_REQUIRED = "Укажите трек";
}
