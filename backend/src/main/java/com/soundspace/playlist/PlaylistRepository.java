package com.soundspace.playlist;

import com.soundspace.library.Track;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select playlist from Playlist playlist where playlist.id = :playlistId")
    Optional<Playlist> findForUpdate(@Param("playlistId") UUID playlistId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select playlist from Playlist playlist where playlist.id = :playlistId")
    Optional<Playlist> findForCoverRead(@Param("playlistId") UUID playlistId);

    @NativeQuery("""
            SELECT count(*) AS "trackCount", coalesce(max(position), 0) AS "lastPosition",
                   coalesce(bool_or(track_id = :trackId), false) AS "alreadyAdded"
            FROM playlist_tracks
            WHERE playlist_id = :playlistId
            """)
    MembershipStatus membershipStatus(@Param("playlistId") UUID playlistId, @Param("trackId") UUID trackId);

    @Modifying
    @NativeQuery("""
            INSERT INTO playlist_tracks (playlist_id, track_id, position)
            SELECT :playlistId, track.id, :position FROM tracks AS track
            WHERE track.id = :trackId
            FOR KEY SHARE
            """)
    int addMembership(@Param("playlistId") UUID playlistId, @Param("trackId") UUID trackId,
                      @Param("position") long position);

    @Modifying
    @NativeQuery("DELETE FROM playlist_tracks WHERE playlist_id = :playlistId AND track_id = :trackId")
    int removeMembership(@Param("playlistId") UUID playlistId, @Param("trackId") UUID trackId);

    interface MembershipStatus {
        long getTrackCount();

        long getLastPosition();

        boolean isAlreadyAdded();
    }
}
