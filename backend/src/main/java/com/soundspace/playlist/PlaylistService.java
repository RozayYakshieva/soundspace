package com.soundspace.playlist;

import com.soundspace.common.ConflictException;
import com.soundspace.common.ForbiddenException;
import com.soundspace.common.IClock;
import com.soundspace.common.ICurrentUser;
import com.soundspace.common.IIdGenerator;
import com.soundspace.common.ImageFormat;
import com.soundspace.common.ImageValidator;
import com.soundspace.common.NotFoundException;
import com.soundspace.library.LibraryService;
import com.soundspace.library.Track;
import com.soundspace.library.TrackNotFoundException;
import com.soundspace.storage.FileStorage;
import com.soundspace.storage.StorageException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.InputStreamSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED;
import static org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK;

@Service
class PlaylistService {
    private static final Logger log = LoggerFactory.getLogger(PlaylistService.class);
    private static final int MAX_TRACKS = 100;

    private final PlaylistRepository playlists;
    private final LibraryService library;
    private final ICurrentUser currentUser;
    private final IIdGenerator ids;
    private final IClock clock;
    private final ImageValidator imageValidator;
    private final FileStorage storage;

    PlaylistService(PlaylistRepository playlists, LibraryService library, ICurrentUser currentUser,
                    IIdGenerator ids, IClock clock, ImageValidator imageValidator, FileStorage storage) {
        this.playlists = playlists;
        this.library = library;
        this.currentUser = currentUser;
        this.ids = ids;
        this.clock = clock;
        this.imageValidator = imageValidator;
        this.storage = storage;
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
            throw new ConflictException("track_id", "Track already added.");
        }
        if (membership.getTrackCount() >= MAX_TRACKS) {
            throw new ConflictException("playlist", "A playlist cannot contain more than 100 tracks.");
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
            throw new NotFoundException("track_id", "Track not found in this playlist.");
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    void delete(UUID playlistId) {
        UUID ownerId = currentUser.userId();
        Playlist playlist = requireOwnedPlaylist(playlists.findForUpdate(playlistId), ownerId);
        playlists.delete(playlist);
        cleanupCoverOnCompletion(playlist.coverKey(), STATUS_COMMITTED);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    Playlist setCover(UUID playlistId, String filename, long size, InputStreamSource content) {
        UUID ownerId = currentUser.userId();
        Playlist playlist = requireOwnedPlaylist(playlists.findForUpdate(playlistId), ownerId);
        try (var image = new BufferedInputStream(content.getInputStream())) {
            ImageFormat format = imageValidator.validate(filename, size, ImageValidator.peekHeader(image));
            String key = "covers/playlists/" + playlistId + "/" + ids.newId() + "." + format.extension();
            if (storage.exists(key)) {
                throw new StorageException("Playlist cover key already exists: " + key, null);
            }
            cleanupCoverOnCompletion(key, STATUS_ROLLED_BACK);
            storage.save(key, image);
            cleanupCoverOnCompletion(playlist.coverKey(), STATUS_COMMITTED);
            playlist.changeCoverKey(key);
            return playlist;
        } catch (IOException e) {
            throw new StorageException("Не удалось прочитать изображение", e);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    PlaylistCover openCover(UUID playlistId) {
        UUID ownerId = currentUser.userId();
        Playlist playlist = requireOwnedPlaylist(playlists.findForCoverRead(playlistId), ownerId);
        String key = playlist.coverKey();
        if (key == null) {
            throw new NotFoundException("cover", "Cover image not found.");
        }
        ImageFormat format = ImageFormat.fromFilename(key)
                .orElseThrow(() -> new StorageException("Unknown playlist cover format: " + key, null));
        var image = storage.read(key)
                .orElseThrow(() -> new StorageException("Cover file is missing for playlist: " + playlistId, null));
        try {
            return new PlaylistCover(image.getContentAsByteArray(), format);
        } catch (IOException e) {
            throw new StorageException("Не удалось прочитать обложку плейлиста", e);
        }
    }

    private void cleanupCoverOnCompletion(String key, int triggerStatus) {
        if (key == null) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == triggerStatus) {
                    try {
                        storage.delete(key);
                    } catch (RuntimeException e) {
                        log.warn("Could not delete playlist cover");
                    }
                }
            }
        });
    }

    record PlaylistCover(byte[] content, ImageFormat format) {
    }

    private Playlist requireOwnedPlaylist(Optional<Playlist> candidate, UUID ownerId) {
        Playlist playlist = candidate.orElseThrow(() -> new NotFoundException("playlist", "Playlist not found."));
        if (!playlist.ownerId().equals(ownerId)) {
            throw new ForbiddenException("playlist", "You do not have access to this playlist.");
        }
        return playlist;
    }
}
