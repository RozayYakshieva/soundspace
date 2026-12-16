package com.soundspace.playlist;

import com.soundspace.common.ConflictException;
import com.soundspace.common.ForbiddenException;
import com.soundspace.common.IClock;
import com.soundspace.common.ICurrentUser;
import com.soundspace.common.IIdGenerator;
import com.soundspace.common.ImageValidator;
import com.soundspace.common.NotFoundException;
import com.soundspace.library.LibraryService;
import com.soundspace.library.Track;
import com.soundspace.storage.FileStorage;
import com.soundspace.storage.StorageException;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PlaylistServiceTest {
    private static final UUID ID = UUID.fromString("5b249eff-6013-4f82-a597-34a0dddc6d09");
    private static final UUID OWNER = UUID.fromString("2b089944-58af-4e31-bacb-d874259c6df1");
    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00.123456789Z");

    private final PlaylistRepository repository = mock(PlaylistRepository.class);
    private final LibraryService library = mock(LibraryService.class);
    private final ICurrentUser currentUser = mock(ICurrentUser.class);
    private final IIdGenerator ids = mock(IIdGenerator.class);
    private final IClock clock = mock(IClock.class);
    private final FileStorage storage = mock(FileStorage.class);
    private final PlaylistService service = new PlaylistService(
            repository, library, currentUser, ids, clock, new ImageValidator(), storage);

    @Test
    void savesAPlaylistWithGeneratedIdAndAuthenticatedOwner() {
        when(ids.newId()).thenReturn(ID);
        when(currentUser.userId()).thenReturn(OWNER);
        when(clock.now()).thenReturn(NOW);
        when(repository.save(any(Playlist.class))).thenAnswer(call -> call.getArgument(0));

        Playlist created = service.create("  Дорога домой  ");

        assertThat(created.getId()).isEqualTo(ID);
        assertThat(created.ownerId()).isEqualTo(OWNER);
        assertThat(created.name()).isEqualTo("  Дорога домой  ");
        assertThat(created.createdAt()).isEqualTo(Instant.parse("2026-12-13T10:00:00.123456Z"));
        assertThat(created.hasCover()).isFalse();
        verify(repository).save(created);
    }

    @Test
    void rejectsAnUnknownPlaylistBeforeReadingItsTracks() {
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listTracks(ID)).isInstanceOf(NotFoundException.class);

        verify(repository, never()).findTracksInPositionOrder(any(), any());
    }

    @Test
    void rejectsAnotherUsersPlaylistBeforeReadingItsTracks() {
        var otherOwnersPlaylist = new Playlist(ID, UUID.randomUUID(), "Чужой плейлист", NOW);
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findById(ID)).thenReturn(Optional.of(otherOwnersPlaylist));

        assertThatThrownBy(() -> service.listTracks(ID)).isInstanceOf(ForbiddenException.class);

        verify(repository, never()).findTracksInPositionOrder(any(), any());
    }

    @Test
    void verifiesPlaylistOwnershipBeforeCheckingTheTrack() {
        var otherOwnersPlaylist = new Playlist(ID, UUID.randomUUID(), "Чужой плейлист", NOW);
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findForUpdate(ID)).thenReturn(Optional.of(otherOwnersPlaylist));

        assertThatThrownBy(() -> service.addTrack(ID, UUID.randomUUID())).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(library);
        verify(repository, never()).membershipStatus(any(), any());
    }

    @Test
    void addsOwnedTrackAfterTheLargestSavedPosition() {
        UUID trackId = UUID.randomUUID();
        var ownedPlaylist = new Playlist(ID, OWNER, "Плейлист", NOW);
        var track = mock(Track.class);
        var membership = mock(PlaylistRepository.MembershipStatus.class);
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findForUpdate(ID)).thenReturn(Optional.of(ownedPlaylist));
        when(library.getOwned(OWNER, trackId)).thenReturn(track);
        when(repository.membershipStatus(ID, trackId)).thenReturn(membership);
        when(membership.getTrackCount()).thenReturn(1L);
        when(membership.getLastPosition()).thenReturn(3_000_000_000L);
        when(repository.addMembership(ID, trackId, 3_000_000_001L)).thenReturn(1);

        assertThat(service.addTrack(ID, trackId)).isSameAs(track);
    }

    @Test
    void reportsDuplicateEvenWhenPlaylistIsFull() {
        UUID trackId = UUID.randomUUID();
        var ownedPlaylist = new Playlist(ID, OWNER, "Плейлист", NOW);
        var membership = mock(PlaylistRepository.MembershipStatus.class);
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findForUpdate(ID)).thenReturn(Optional.of(ownedPlaylist));
        when(repository.membershipStatus(ID, trackId)).thenReturn(membership);
        when(membership.isAlreadyAdded()).thenReturn(true);
        when(membership.getTrackCount()).thenReturn(100L);

        assertThatThrownBy(() -> service.addTrack(ID, trackId))
                .isInstanceOf(ConflictException.class).hasMessage("Track already added.");

        verify(repository, never()).addMembership(any(), any(), anyLong());
    }

    @Test
    void doesNotRemoveMembershipFromAnotherUsersPlaylist() {
        var otherOwnersPlaylist = new Playlist(ID, UUID.randomUUID(), "Чужой плейлист", NOW);
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findForUpdate(ID)).thenReturn(Optional.of(otherOwnersPlaylist));

        assertThatThrownBy(() -> service.removeTrack(ID, UUID.randomUUID())).isInstanceOf(ForbiddenException.class);

        verify(repository, never()).removeMembership(any(), any());
        verifyNoInteractions(library);
    }

    @Test
    void reportsMissingMembershipInOwnedPlaylist() {
        UUID trackId = UUID.randomUUID();
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findForUpdate(ID)).thenReturn(Optional.of(new Playlist(ID, OWNER, "Плейлист", NOW)));
        when(repository.removeMembership(ID, trackId)).thenReturn(0);

        assertThatThrownBy(() -> service.removeTrack(ID, trackId))
                .isInstanceOf(NotFoundException.class).hasMessage("Track not found in this playlist.");

        verifyNoInteractions(library);
    }

    @Test
    void deletesOnlyTheLockedPlaylistOwnedByTheRequester() {
        var owned = new Playlist(ID, OWNER, "Плейлист", NOW);
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findForUpdate(ID)).thenReturn(Optional.of(owned));

        service.delete(ID);

        verify(repository).delete(owned);
        verifyNoInteractions(library);
    }

    @Test
    void rejectsDeletionOfAnotherUsersPlaylist() {
        var foreign = new Playlist(ID, UUID.randomUUID(), "Чужой плейлист", NOW);
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findForUpdate(ID)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.delete(ID)).isInstanceOf(ForbiddenException.class);

        verify(repository, never()).delete(any(Playlist.class));
    }

    @Test
    void rejectsDeletionOfAMissingPlaylist() {
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findForUpdate(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(ID)).isInstanceOf(NotFoundException.class);

        verify(repository, never()).delete(any(Playlist.class));
    }

    @Test
    void rejectsAnotherUsersCoverUploadBeforeOpeningTheFile() {
        var foreign = new Playlist(ID, UUID.randomUUID(), "Чужой плейлист", NOW);
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findForUpdate(ID)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.setCover(ID, "cover.png", 8, () -> {
            throw new AssertionError("Unexpected image read");
        })).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(storage);
    }

    @Test
    void keepsCurrentCoverWhenTheGeneratedFileKeyAlreadyExists() {
        UUID coverId = UUID.randomUUID();
        String key = "covers/playlists/" + ID + "/" + coverId + ".png";
        var playlist = new Playlist(ID, OWNER, "Плейлист", NOW);
        playlist.changeCoverKey(key);
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        when(currentUser.userId()).thenReturn(OWNER);
        when(ids.newId()).thenReturn(coverId);
        when(repository.findForUpdate(ID)).thenReturn(Optional.of(playlist));
        when(storage.exists(key)).thenReturn(true);

        assertThatThrownBy(() -> service.setCover(ID, "cover.png", png.length, () -> new ByteArrayInputStream(png)))
                .isInstanceOf(StorageException.class);

        assertThat(playlist.coverKey()).isEqualTo(key);
        verify(storage, never()).save(any(), any());
        verify(storage, never()).delete(any());
    }

    @Test
    void readsCoverBytesFromTheCurrentKey() {
        String key = "covers/playlists/" + ID + "/cover.jpg";
        var playlist = new Playlist(ID, OWNER, "Плейлист", NOW);
        playlist.changeCoverKey(key);
        byte[] content = {1, 2, 3};
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findForCoverRead(ID)).thenReturn(Optional.of(playlist));
        when(storage.read(key)).thenReturn(Optional.of(new ByteArrayResource(content)));

        var cover = service.openCover(ID);

        assertThat(cover.format().mimeType()).isEqualTo("image/jpeg");
        assertThat(cover.content()).containsExactly(content);
    }

    @Test
    void listsOnlyThroughTheOwnerScopedQuery() {
        var owned = new Playlist(ID, OWNER, "Дорога домой", NOW);
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findByOwnerIdOrderByCreatedAtDescIdAsc(OWNER)).thenReturn(List.of(owned));

        assertThat(service.list()).containsExactly(owned);
        verify(repository).findByOwnerIdOrderByCreatedAtDescIdAsc(OWNER);
    }
}
