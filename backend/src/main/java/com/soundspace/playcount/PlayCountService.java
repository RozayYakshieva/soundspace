package com.soundspace.playcount;

import com.soundspace.common.IClock;
import com.soundspace.library.LibraryService;
import com.soundspace.library.Track;
import com.soundspace.library.TrackNotFoundException;
import com.soundspace.library.ValidationException;
import com.soundspace.library.ValidationException.Kind;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class PlayCountService {

    static final String ENDED = "ended";
    static final String SEEK = "seek";
    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private final LibraryService library;
    private final PlayCountRepository plays;
    private final IClock clock;

    public PlayCountService(LibraryService library, PlayCountRepository plays, IClock clock) {
        this.library = library;
        this.plays = plays;
        this.clock = clock;
    }

    @Transactional
    public int countOnce(UUID userId, UUID trackId, UUID playbackId, String event, BigDecimal positionSeconds) {
        Track track = library.getOwned(userId, trackId);
        validate(playbackId, event, positionSeconds);

        if (isCountable(track, event, positionSeconds)
                && plays.insertIfNew(trackId, playbackId, event, clock.now()) == 1) {
            plays.incrementPlayCount(trackId);
        }
        return plays.findPlayCount(trackId).orElseThrow(TrackNotFoundException::new);
    }

    // ended считается всегда; seek только если позиция строго больше половины длительности
    private static boolean isCountable(Track track, String event, BigDecimal positionSeconds) {
        if (ENDED.equals(event)) {
            return true;
        }
        return positionSeconds.multiply(TWO).compareTo(track.getDurationSeconds()) > 0;
    }

    private static void validate(UUID playbackId, String event, BigDecimal positionSeconds) {
        if (playbackId == null) {
            throw new ValidationException(Kind.INVALID_FIELD, "playback_id",
                    "Укажите идентификатор прослушивания");
        }
        if (!ENDED.equals(event) && !SEEK.equals(event)) {
            throw new ValidationException(Kind.INVALID_FIELD, "event", "Неизвестное событие прослушивания");
        }
        if (SEEK.equals(event) && (positionSeconds == null || positionSeconds.signum() < 0)) {
            throw new ValidationException(Kind.INVALID_FIELD, "position_seconds",
                    "Укажите позицию перемотки в секундах (не меньше 0)");
        }
    }
}
