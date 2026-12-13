package com.soundspace.playlist;

import com.soundspace.common.IClock;
import com.soundspace.common.ICurrentUser;
import com.soundspace.common.IIdGenerator;
import com.soundspace.common.ResourceForbiddenException;
import com.soundspace.common.ResourceNotFoundException;
import com.soundspace.library.Track;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
class PlaylistService {
    private final PlaylistRepository playlists;
    private final ICurrentUser currentUser;
    private final IIdGenerator ids;
    private final IClock clock;

    PlaylistService(PlaylistRepository playlists, ICurrentUser currentUser, IIdGenerator ids, IClock clock) {
        this.playlists = playlists;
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
        Playlist playlist = playlists.findById(playlistId)
                .orElseThrow(() -> new ResourceNotFoundException("playlist", "Плейлист не найден"));
        if (!playlist.ownerId().equals(ownerId)) {
            throw new ResourceForbiddenException("playlist", "Нет доступа к плейлисту");
        }
        return playlists.findTracksInPositionOrder(playlistId, ownerId);
    }
}
