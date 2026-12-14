package com.soundspace.playlist;

import com.soundspace.common.ConflictException;
import com.soundspace.common.ForbiddenException;
import com.soundspace.common.IClock;
import com.soundspace.common.ICurrentUser;
import com.soundspace.common.IIdGenerator;
import com.soundspace.common.NotFoundException;
import com.soundspace.library.LibraryService;
import com.soundspace.library.Track;
import com.soundspace.library.TrackNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class PlaylistService {
    private static final int MAX_TRACKS = 100;

    private final PlaylistRepository playlists;
    private final LibraryService library;
    private final ICurrentUser currentUser;
    private final IIdGenerator ids;
    private final IClock clock;

    PlaylistService(PlaylistRepository playlists, LibraryService library, ICurrentUser currentUser,
                    IIdGenerator ids, IClock clock) {
        this.playlists = playlists;
        this.library = library;
        this.currentUser = currentUser;
        this.ids = ids;
        this.clock = clock;
    }

    Playlist create(String name) {
        // PostgreSQL stores timestamps at microsecond precision.
        var createdAt = clock.now().truncatedTo(ChronoUnit.MICROS);
        return playlists.save(new Playlist(ids.newId(), currentUser.userId(), name, createdAt));
    }

    List<Playlist> list() {
        return playlists.findByOwnerIdOrderByCreatedAtDescIdAsc(currentUser.userId());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    List<Track> listTracks(UUID playlistId) {
        UUID ownerId = currentUser.userId();
        requireOwnedPlaylist(playlists.findById(playlistId), ownerId);
        return playlists.findTracksInPositionOrder(playlistId, ownerId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    Track addTrack(UUID playlistId, UUID trackId) {
        UUID ownerId = currentUser.userId();
        requireOwnedPlaylist(playlists.findForUpdate(playlistId), ownerId);
        Track track = library.getOwned(ownerId, trackId);

        var membership = playlists.membershipStatus(playlistId, trackId);
        if (membership.isAlreadyAdded()) {
            throw new ConflictException("track_id", "Трек уже добавлен");
        }
        if (membership.getTrackCount() >= MAX_TRACKS) {
            throw new ConflictException("playlist", "В плейлисте не может быть больше 100 треков");
        }
        long position = Math.incrementExact(membership.getLastPosition());
        if (playlists.addMembership(playlistId, trackId, position) == 0) {
            throw new TrackNotFoundException();
        }
        return track;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    void removeTrack(UUID playlistId, UUID trackId) {
        UUID ownerId = currentUser.userId();
        requireOwnedPlaylist(playlists.findForUpdate(playlistId), ownerId);
        if (playlists.removeMembership(playlistId, trackId) == 0) {
            throw new NotFoundException("track_id", "Трек не найден в плейлисте");
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    void delete(UUID playlistId) {
        UUID ownerId = currentUser.userId();
        Playlist playlist = requireOwnedPlaylist(playlists.findForUpdate(playlistId), ownerId);
        playlists.delete(playlist);
    }

    private Playlist requireOwnedPlaylist(Optional<Playlist> candidate, UUID ownerId) {
        Playlist playlist = candidate.orElseThrow(() -> new NotFoundException("playlist", "Плейлист не найден"));
        if (!playlist.ownerId().equals(ownerId)) {
            throw new ForbiddenException("playlist", "Нет доступа к плейлисту");
        }
        return playlist;
    }
}
