package com.soundspace.playcount;

import com.soundspace.library.Track;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface PlayCountRepository extends Repository<Track, UUID> {

    // если прослушивание новое: 1; если с таким playback_id уже считали: 0
    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO counted_plays (track_id, playback_id, event, counted_at)
            VALUES (:trackId, :playbackId, :event, :countedAt)
            ON CONFLICT (track_id, playback_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfNew(
            @Param("trackId") UUID trackId,
            @Param("playbackId") UUID playbackId,
            @Param("event") String event,
            @Param("countedAt") Instant countedAt
    );

    @Modifying
    @Transactional
    @Query("update Track t set t.playCount = t.playCount + 1 where t.id = :trackId")
    int incrementPlayCount(@Param("trackId") UUID trackId);

    @Query("select t.playCount from Track t where t.id = :trackId")
    Optional<Integer> findPlayCount(@Param("trackId") UUID trackId);
}
