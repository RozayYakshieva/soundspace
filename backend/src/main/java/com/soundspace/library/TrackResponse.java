package com.soundspace.library;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TrackResponse(
        UUID id,
        String title,
        String author,
        String genre,
        @JsonProperty("album_title") String albumTitle,
        @JsonProperty("duration_seconds") BigDecimal durationSeconds,
        @JsonProperty("play_count") int playCount,
        @JsonProperty("cover_available") boolean coverAvailable,
        @JsonProperty("created_at") Instant createdAt
) {
    public static TrackResponse from(Track t) {
        return new TrackResponse(t.getId(), t.getTitle(), t.getAuthor(), t.getGenre(),
                t.getAlbumTitle(), t.getDurationSeconds(), t.getPlayCount(),
                t.getCoverKey() != null, t.getCreatedAt());
    }
}
