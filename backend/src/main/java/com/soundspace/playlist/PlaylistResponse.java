package com.soundspace.playlist;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.UUID;

record PlaylistResponse(
        UUID id,
        String name,
        @JsonProperty("cover_available") boolean coverAvailable,
        @JsonProperty("created_at") Instant createdAt
) {
    static PlaylistResponse from(Playlist playlist) {
        return new PlaylistResponse(playlist.getId(), playlist.name(), playlist.hasCover(), playlist.createdAt());
    }
}
