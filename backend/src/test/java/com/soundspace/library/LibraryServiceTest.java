package com.soundspace.library;

import com.soundspace.common.IClock;
import com.soundspace.common.IIdGenerator;
import com.soundspace.storage.FileStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LibraryServiceTest {

    private static final UUID OWNER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID TRACK_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final String KEY = "audio/" + TRACK_ID + ".mp3";
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Resource SAVED = new ByteArrayResource(new byte[]{1});

    @Mock FileStorage storage;
    @Mock IAudioMetadataReader metadata;
    @Mock TrackRepository tracks;
    @Mock IIdGenerator ids;
    @Mock IClock clock;

    private LibraryService service;

    @BeforeEach
    void setUp() {
        service = new LibraryService(new TrackUploadValidator(), storage, metadata, tracks, ids, clock);
        lenient().when(ids.newId()).thenReturn(TRACK_ID);
        lenient().when(clock.now()).thenReturn(NOW);
    }

    private Track upload() {
        return service.upload(OWNER, " Song ", "Artist", "song.mp3", 1000,
                new ByteArrayInputStream(new byte[]{1}));
    }

    @Test
    void uploadStoresFileAndSavesTrack() {
        when(storage.read(KEY)).thenReturn(Optional.of(SAVED));
        when(metadata.readDurationSeconds(SAVED, AudioFormat.MP3)).thenReturn(new BigDecimal("215.5"));
        when(tracks.save(any(Track.class))).thenAnswer(inv -> inv.getArgument(0));

        Track result = upload();

        assertEquals(TRACK_ID, result.getId());
        assertEquals(OWNER, result.getOwnerId());
        assertEquals("Song", result.getTitle());
        assertEquals("Artist", result.getAuthor());
        assertEquals(new BigDecimal("215.5"), result.getDurationSeconds());
        assertEquals(KEY, result.getAudioKey());
        assertEquals(1000, result.getFileSize());
        assertEquals(AudioFormat.MP3, result.getFormat());
        assertEquals(0, result.getPlayCount());
        assertEquals(NOW, result.getCreatedAt());
        verify(storage).save(eq(KEY), any(InputStream.class));
        verify(storage, never()).delete(any());
    }

    @Test
    void invalidInputTouchesNothing() {
        assertThrows(ValidationException.class, () -> service.upload(
                OWNER, "", "Artist", "song.mp3", 1000, new ByteArrayInputStream(new byte[]{1})));

        verifyNoInteractions(storage, metadata, tracks);
    }

    @Test
    void databaseFailureDeletesUploadedFile() {
        when(storage.read(KEY)).thenReturn(Optional.of(SAVED));
        when(metadata.readDurationSeconds(SAVED, AudioFormat.MP3)).thenReturn(BigDecimal.TEN);
        when(tracks.save(any(Track.class))).thenThrow(new IllegalStateException("db down"));

        assertThrows(IllegalStateException.class, this::upload);

        verify(storage).delete(KEY);
    }

    @Test
    void unreadableAudioDeletesFileAndSavesNothing() {
        when(storage.read(KEY)).thenReturn(Optional.of(SAVED));
        when(metadata.readDurationSeconds(SAVED, AudioFormat.MP3))
                .thenThrow(new ValidationException(ValidationException.Kind.UNSUPPORTED_FORMAT, "audio", "x"));

        assertThrows(ValidationException.class, this::upload);

        verify(storage).delete(KEY);
        verifyNoInteractions(tracks);
    }

    @Test
    void zeroDurationIsRejectedAndFileDeleted() {
        when(storage.read(KEY)).thenReturn(Optional.of(SAVED));
        when(metadata.readDurationSeconds(SAVED, AudioFormat.MP3)).thenReturn(BigDecimal.ZERO);

        ValidationException e = assertThrows(ValidationException.class, this::upload);

        assertEquals("Неподдерживаемый формат файла", e.getMessage());
        verify(storage).delete(KEY);
        verifyNoInteractions(tracks);
    }

    @Test
    void listReturnsOwnTracksFromRepository() {
        Track track = new Track(TRACK_ID, OWNER, "Song", "Artist", BigDecimal.ONE,
                KEY, 1000, AudioFormat.MP3, NOW);
        when(tracks.findByOwnerIdOrderByUploadOrderDesc(OWNER)).thenReturn(List.of(track));

        assertEquals(List.of(track), service.list(OWNER));
    }
}
