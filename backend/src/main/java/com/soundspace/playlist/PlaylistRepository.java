package com.soundspace.playlist;

import com.soundspace.library.Track;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

interface PlaylistRepository extends JpaRepository<Playlist, UUID> {
    List<Playlist> findByOwnerIdOrderByCreatedAtDescIdAsc(UUID ownerId);

    @NativeQuery("""
            SELECT track.*
            FROM playlist_tracks AS membership
            JOIN tracks AS track ON track.id = membership.track_id
            WHERE membership.playlist_id = :playlistId AND track.owner_id = :ownerId
            ORDER BY membership.position
            """)
    List<Track> findTracksInPositionOrder(@Param("playlistId") UUID playlistId, @Param("ownerId") UUID ownerId);
}
