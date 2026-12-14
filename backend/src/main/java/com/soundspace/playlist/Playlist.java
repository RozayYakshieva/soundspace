package com.soundspace.playlist;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "playlists")
class Playlist implements Persistable<UUID> {
    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "cover_key")
    private String coverKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Transient
    private boolean newPlaylist = true;

    protected Playlist() {
    }

    Playlist(UUID id, UUID ownerId, String name, Instant createdAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.name = name;
        this.createdAt = createdAt;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return newPlaylist;
    }

    @PostLoad
    @PostPersist
    void markExisting() {
        newPlaylist = false;
    }

    UUID ownerId() {
        return ownerId;
    }

    String name() {
        return name;
    }

    String coverKey() {
        return coverKey;
    }

    void changeCoverKey(String key) {
        this.coverKey = key;
    }

    boolean hasCover() {
        return coverKey != null;
    }

    Instant createdAt() {
        return createdAt;
    }
}
