package com.soundspace.playlist;

import com.soundspace.common.IClock;
import com.soundspace.common.ICurrentUser;
import com.soundspace.common.IIdGenerator;
import org.springframework.stereotype.Service;

import java.time.temporal.ChronoUnit;
import java.util.List;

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
}
