package com.soundspace.playcount;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.soundspace.common.ICurrentUser;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tracks/{id}/plays")
class PlayCountController {

    private final PlayCountService plays;
    private final ICurrentUser currentUser;

    PlayCountController(PlayCountService plays, ICurrentUser currentUser) {
        this.plays = plays;
        this.currentUser = currentUser;
    }

    @PostMapping
    PlayCountResponse register(@PathVariable UUID id, @RequestBody PlayRequest request) {
        int count = plays.countOnce(currentUser.userId(), id,
                request.playbackId(), request.event(), request.positionSeconds());
        return new PlayCountResponse(count);
    }

    record PlayRequest(
            @JsonProperty("playback_id") UUID playbackId,
            String event,
            @JsonProperty("position_seconds") BigDecimal positionSeconds
    ) {
    }

    record PlayCountResponse(@JsonProperty("play_count") int playCount) {
    }
}
