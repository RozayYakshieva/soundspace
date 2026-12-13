package com.soundspace.library;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@Table(name = "tracks")
public class Track {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 50)
    private String author;

    @Column(length = 50)
    private String genre;

    @Column(name = "album_title", length = 50)
    private String albumTitle;

    @Column(name = "duration_seconds", nullable = false)
    private BigDecimal durationSeconds;

    @Column(name = "audio_key", nullable = false, unique = true)
    private String audioKey;

    @Column(name = "cover_key")
    private String coverKey;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private AudioFormat format;

    @Column(name = "play_count", nullable = false)
    private int playCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    // Генерируется базой (GENERATED ALWAYS AS IDENTITY): не вставляем и не обновляем
    @Column(name = "upload_order", insertable = false, updatable = false)
    private Long uploadOrder;

    protected Track() {
    }

    public Track(UUID id, UUID ownerId, String title, String author, BigDecimal durationSeconds,
                 String audioKey, long fileSize, AudioFormat format, Instant createdAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.title = title;
        this.author = author;
        this.durationSeconds = durationSeconds;
        this.audioKey = audioKey;
        this.fileSize = fileSize;
        this.format = format;
        this.createdAt = createdAt;
        this.playCount = 0;
    }

    public void changeGenre(String genre) {
        this.genre = genre;
    }

    public void changeAlbumTitle(String albumTitle) {
        this.albumTitle = albumTitle;
    }

    public void changeCoverKey(String coverKey) {
        this.coverKey = coverKey;
    }

    public UUID getId() { return id; }
    public UUID getOwnerId() { return ownerId; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public String getGenre() { return genre; }
    public String getAlbumTitle() { return albumTitle; }
    public BigDecimal getDurationSeconds() { return durationSeconds; }
    public String getAudioKey() { return audioKey; }
    public String getCoverKey() { return coverKey; }
    public long getFileSize() { return fileSize; }
    public AudioFormat getFormat() { return format; }
    public int getPlayCount() { return playCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getUploadOrder() { return uploadOrder; }
}
