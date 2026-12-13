package com.soundspace.library;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

public interface TrackRepository extends JpaRepository<Track, UUID> {

    // только свои треки, новые сверху
    List<Track> findByOwnerIdOrderByUploadOrderDesc(UUID ownerId);

    // Меняет ключ обложки. Возвращает число обновлённых строк (0, если трек удалён)
    @Modifying
    @Transactional
    @Query("update Track t set t.coverKey = :coverKey where t.id = :id")
    int updateCoverKey(@Param("id") UUID id, @Param("coverKey") String coverKey);
}
