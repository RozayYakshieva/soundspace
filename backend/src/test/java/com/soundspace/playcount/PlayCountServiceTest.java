package com.soundspace.playcount;

import com.soundspace.common.IClock;
import com.soundspace.library.AudioFormat;
import com.soundspace.library.LibraryService;
import com.soundspace.library.Track;
import com.soundspace.library.TrackAccessDeniedException;
import com.soundspace.library.TrackNotFoundException;
import com.soundspace.library.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlayCountServiceTest {

    private static final UUID OWNER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID TRACK_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID OTHER_USER = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID PLAYBACK_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");

    @Mock LibraryService library;
    @Mock PlayCountRepository plays;
    @Mock IClock clock;

    private PlayCountService service;

    // Длительность 200 секунд: половина это 100
    private final Track track = new Track(TRACK_ID, OWNER, "Song", "Artist", new BigDecimal("200"),
            "audio/" + TRACK_ID + ".mp3", 1000, AudioFormat.MP3, NOW);

    @BeforeEach
    void setUp() {
        service = new PlayCountService(library, plays, clock);
        lenient().when(clock.now()).thenReturn(NOW);
        lenient().when(library.getOwned(OWNER, TRACK_ID)).thenReturn(track);
    }

    private void assertInvalid(String field, String message, Runnable action) {
        ValidationException e = assertThrows(ValidationException.class, action::run);
        assertEquals(ValidationException.Kind.INVALID_FIELD, e.getKind());
        assertEquals(field, e.getField());
        assertEquals(message, e.getMessage());
    }

    @Test
    void endedCountsNewPlaybackAndReturnsCurrentValue() {
        when(plays.insertIfNew(TRACK_ID, PLAYBACK_ID, "ended", NOW)).thenReturn(1);
        when(plays.findPlayCount(TRACK_ID)).thenReturn(Optional.of(6));

        int result = service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "ended", null);

        assertEquals(6, result);
        verify(plays).incrementPlayCount(TRACK_ID);
    }

    @Test
    void repeatedPlaybackIdDoesNotIncrementAgain() {
        when(plays.insertIfNew(TRACK_ID, PLAYBACK_ID, "ended", NOW)).thenReturn(0);
        when(plays.findPlayCount(TRACK_ID)).thenReturn(Optional.of(5));

        int result = service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "ended", null);

        assertEquals(5, result);
        verify(plays, never()).incrementPlayCount(any());
    }

    @Test
    void seekPastHalfIsCounted() {
        when(plays.insertIfNew(TRACK_ID, PLAYBACK_ID, "seek", NOW)).thenReturn(1);
        when(plays.findPlayCount(TRACK_ID)).thenReturn(Optional.of(1));

        int result = service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "seek", new BigDecimal("100.001"));

        assertEquals(1, result);
        verify(plays).incrementPlayCount(TRACK_ID);
    }

    @Test
    void seekExactlyToHalfIsNotCounted() {
        when(plays.findPlayCount(TRACK_ID)).thenReturn(Optional.of(3));

        int result = service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "seek", new BigDecimal("100"));

        assertEquals(3, result);
        verify(plays, never()).insertIfNew(any(), any(), any(), any());
        verify(plays, never()).incrementPlayCount(any());
    }

    @Test
    void seekBeforeHalfIsNotCounted() {
        when(plays.findPlayCount(TRACK_ID)).thenReturn(Optional.of(3));

        int result = service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "seek", new BigDecimal("10"));

        assertEquals(3, result);
        verify(plays, never()).insertIfNew(any(), any(), any(), any());
        verify(plays, never()).incrementPlayCount(any());
    }

    @Test
    void seekToStartIsAllowedButNotCounted() {
        when(plays.findPlayCount(TRACK_ID)).thenReturn(Optional.of(3));

        assertEquals(3, service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "seek", BigDecimal.ZERO));

        verify(plays, never()).incrementPlayCount(any());
    }

    @Test
    void seekWithoutPositionIsRejected() {
        assertInvalid("position_seconds", "Укажите позицию перемотки в секундах (не меньше 0)",
                () -> service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "seek", null));

        verifyNoInteractions(plays);
    }

    @Test
    void seekWithNegativePositionIsRejected() {
        assertInvalid("position_seconds", "Укажите позицию перемотки в секундах (не меньше 0)",
                () -> service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "seek", new BigDecimal("-1")));

        verifyNoInteractions(plays);
    }

    @Test
    void unknownEventIsRejected() {
        assertInvalid("event", "Неизвестное событие прослушивания",
                () -> service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "pause", null));
        assertInvalid("event", "Неизвестное событие прослушивания",
                () -> service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, null, null));

        verifyNoInteractions(plays);
    }

    @Test
    void missingPlaybackIdIsRejected() {
        assertInvalid("playback_id", "Укажите идентификатор прослушивания",
                () -> service.countOnce(OWNER, TRACK_ID, null, "ended", null));

        verifyNoInteractions(plays);
    }

    @Test
    void foreignTrackIsForbiddenAndNothingIsCounted() {
        when(library.getOwned(OTHER_USER, TRACK_ID)).thenThrow(new TrackAccessDeniedException());

        assertThrows(TrackAccessDeniedException.class,
                () -> service.countOnce(OTHER_USER, TRACK_ID, PLAYBACK_ID, "ended", null));

        verifyNoInteractions(plays);
    }

    @Test
    void missingTrackIsNotFoundAndNothingIsCounted() {
        when(library.getOwned(OWNER, TRACK_ID)).thenThrow(new TrackNotFoundException());

        assertThrows(TrackNotFoundException.class,
                () -> service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "ended", null));

        verifyNoInteractions(plays);
    }

    @Test
    void trackDeletedWhileCountingIsNotFound() {
        when(plays.insertIfNew(TRACK_ID, PLAYBACK_ID, "ended", NOW)).thenReturn(1);
        when(plays.findPlayCount(TRACK_ID)).thenReturn(Optional.empty());

        assertThrows(TrackNotFoundException.class,
                () -> service.countOnce(OWNER, TRACK_ID, PLAYBACK_ID, "ended", null));
    }
}
