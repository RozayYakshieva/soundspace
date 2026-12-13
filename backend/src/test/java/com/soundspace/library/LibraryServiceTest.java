package com.soundspace.library;

import com.soundspace.common.IClock;
import com.soundspace.common.IIdGenerator;
import com.soundspace.storage.FileStorage;
import com.soundspace.storage.StorageException;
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
    private static final UUID OTHER_USER = UUID.fromString("33333333-3333-3333-3333-333333333333");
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
        service = new LibraryService(new TrackUploadValidator(), new TrackMetadataValidator(),
                storage, metadata, tracks, ids, clock);
        lenient().when(ids.newId()).thenReturn(TRACK_ID);
        lenient().when(clock.now()).thenReturn(NOW);
    }

    private Track upload() {
        return service.upload(OWNER, " Song ", "Artist", "song.mp3", 1000,
                new ByteArrayInputStream(new byte[]{1}));
    }

    private Track ownTrack() {
        return new Track(TRACK_ID, OWNER, "Song", "Artist", BigDecimal.ONE,
                KEY, 1000, AudioFormat.MP3, NOW);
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
        Track track = ownTrack();
        when(tracks.findByOwnerIdOrderByUploadOrderDesc(OWNER)).thenReturn(List.of(track));

        assertEquals(List.of(track), service.list(OWNER));
    }

    @Test
    void getOwnedReturnsOwnTrack() {
        Track track = ownTrack();
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(track));

        assertSame(track, service.getOwned(OWNER, TRACK_ID));
    }

    @Test
    void getOwnedOfMissingTrackIsNotFound() {
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.empty());

        assertThrows(TrackNotFoundException.class, () -> service.getOwned(OWNER, TRACK_ID));
    }

    @Test
    void getOwnedOfForeignTrackIsForbidden() {
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(ownTrack()));

        assertThrows(TrackAccessDeniedException.class, () -> service.getOwned(OTHER_USER, TRACK_ID));
    }

    @Test
    void updateMetadataSetsGenreAndAlbum() {
        Track track = ownTrack();
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(track));
        when(tracks.save(any(Track.class))).thenAnswer(inv -> inv.getArgument(0));

        Track result = service.updateMetadata(OWNER, TRACK_ID, "  Rock ", "Album");

        assertEquals("Rock", result.getGenre());
        assertEquals("Album", result.getAlbumTitle());
        verify(tracks).save(track);
    }

    @Test
    void updateMetadataKeepsFieldsThatWereNotSent() {
        Track track = ownTrack();
        track.changeAlbumTitle("Old album");
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(track));
        when(tracks.save(any(Track.class))).thenAnswer(inv -> inv.getArgument(0));

        Track result = service.updateMetadata(OWNER, TRACK_ID, "Rock", null);

        assertEquals("Rock", result.getGenre());
        assertEquals("Old album", result.getAlbumTitle());
    }

    @Test
    void updateMetadataClearsFieldsSentAsBlank() {
        Track track = ownTrack();
        track.changeGenre("Rock");
        track.changeAlbumTitle("Old album");
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(track));
        when(tracks.save(any(Track.class))).thenAnswer(inv -> inv.getArgument(0));

        Track result = service.updateMetadata(OWNER, TRACK_ID, "", "\u00A0");

        assertNull(result.getGenre());
        assertNull(result.getAlbumTitle());
    }

    @Test
    void updateMetadataWithoutFieldsChangesNothing() {
        Track track = ownTrack();
        track.changeGenre("Rock");
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(track));
        when(tracks.save(any(Track.class))).thenAnswer(inv -> inv.getArgument(0));

        Track result = service.updateMetadata(OWNER, TRACK_ID, null, null);

        assertEquals("Rock", result.getGenre());
        assertNull(result.getAlbumTitle());
    }

    @Test
    void updateMetadataRejectsTooLongValueAndChangesNothing() {
        Track track = ownTrack();
        track.changeAlbumTitle("Old album");
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(track));

        ValidationException e = assertThrows(ValidationException.class,
                () -> service.updateMetadata(OWNER, TRACK_ID, "Rock", "a".repeat(51)));

        assertEquals("album_title", e.getField());
        assertNull(track.getGenre());                      // допустимый жанр тоже не применился
        assertEquals("Old album", track.getAlbumTitle());
        verify(tracks, never()).save(any(Track.class));
    }

    @Test
    void updateMetadataOfForeignTrackIsForbidden() {
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(ownTrack()));

        assertThrows(TrackAccessDeniedException.class,
                () -> service.updateMetadata(OTHER_USER, TRACK_ID, "Rock", null));

        verify(tracks, never()).save(any(Track.class));
    }

    @Test
    void updateMetadataOfMissingTrackIsNotFound() {
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.empty());

        assertThrows(TrackNotFoundException.class,
                () -> service.updateMetadata(OWNER, TRACK_ID, "Rock", null));
    }

    @Test
    void openAudioReturnsFileOfOwnTrack() {
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(ownTrack()));
        when(storage.read(KEY)).thenReturn(Optional.of(SAVED));

        TrackAudio audio = service.openAudio(OWNER, TRACK_ID);

        assertSame(SAVED, audio.resource());
        assertEquals(AudioFormat.MP3, audio.format());
    }

    @Test
    void openAudioOfMissingTrackIsNotFound() {
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.empty());

        assertThrows(TrackNotFoundException.class, () -> service.openAudio(OWNER, TRACK_ID));
        verifyNoInteractions(storage);
    }

    @Test
    void openAudioOfForeignTrackIsForbidden() {
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(ownTrack()));

        assertThrows(TrackAccessDeniedException.class, () -> service.openAudio(OTHER_USER, TRACK_ID));
        verifyNoInteractions(storage);
    }

    @Test
    void openAudioFailsWhenFileIsMissingInStorage() {
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(ownTrack()));
        when(storage.read(KEY)).thenReturn(Optional.empty());

        assertThrows(StorageException.class, () -> service.openAudio(OWNER, TRACK_ID));
    }

    @Test
    void deleteRemovesRecordAndFile() {
        Track track = ownTrack();
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(track));

        service.delete(OWNER, TRACK_ID);

        verify(tracks).delete(track);
        verify(storage).delete(KEY);
    }

    @Test
    void deleteAlsoRemovesCoverFile() {
        Track track = mock(Track.class);
        when(track.getOwnerId()).thenReturn(OWNER);
        when(track.getAudioKey()).thenReturn(KEY);
        when(track.getCoverKey()).thenReturn("covers/c.png");
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(track));

        service.delete(OWNER, TRACK_ID);

        verify(storage).delete(KEY);
        verify(storage).delete("covers/c.png");
    }

    @Test
    void deleteOfForeignTrackChangesNothing() {
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(ownTrack()));

        assertThrows(TrackAccessDeniedException.class, () -> service.delete(OTHER_USER, TRACK_ID));

        verify(tracks, never()).delete(any(Track.class));
        verifyNoInteractions(storage);
    }

    @Test
    void deleteOfMissingTrackIsNotFound() {
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.empty());

        assertThrows(TrackNotFoundException.class, () -> service.delete(OWNER, TRACK_ID));
        verifyNoInteractions(storage);
    }

    @Test
    void deletePropagatesFileStorageFailure() {
        Track track = ownTrack();
        when(tracks.findById(TRACK_ID)).thenReturn(Optional.of(track));
        doThrow(new StorageException("disk error", null)).when(storage).delete(KEY);

        assertThrows(StorageException.class, () -> service.delete(OWNER, TRACK_ID));

        var order = inOrder(tracks, storage);
        order.verify(tracks).delete(track);
        order.verify(tracks).flush();
        order.verify(storage).delete(KEY);
    }
}
