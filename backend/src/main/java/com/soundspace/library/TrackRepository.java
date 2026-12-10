package com.soundspace.library;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TrackRepository extends JpaRepository<Track, UUID> {

    // только свои треки, новые сверху
    List<Track> findByOwnerIdOrderByUploadOrderDesc(UUID ownerId);
}
