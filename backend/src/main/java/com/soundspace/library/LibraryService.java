package com.soundspace.library;

import com.soundspace.common.IClock;
import com.soundspace.common.IIdGenerator;
import com.soundspace.common.ImageFormat;
import com.soundspace.common.ImageValidator;
import com.soundspace.common.InvalidImageException;
import com.soundspace.common.NotFoundException;
import com.soundspace.library.ValidationException.Kind;
import com.soundspace.storage.FileStorage;
import com.soundspace.storage.StorageException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class LibraryService {

    private static final Logger log = LoggerFactory.getLogger(LibraryService.class);

    private final TrackUploadValidator validator;
    private final TrackMetadataValidator metadataValidator;
    private final ImageValidator imageValidator;
    private final FileStorage storage;
    private final IAudioMetadataReader metadata;
    private final TrackRepository tracks;
    private final IIdGenerator ids;
    private final IClock clock;

    public LibraryService(TrackUploadValidator validator, TrackMetadataValidator metadataValidator,
                          ImageValidator imageValidator, FileStorage storage,
                          IAudioMetadataReader metadata, TrackRepository tracks,
                          IIdGenerator ids, IClock clock) {
        this.validator = validator;
        this.metadataValidator = metadataValidator;
        this.imageValidator = imageValidator;
        this.storage = storage;
        this.metadata = metadata;
        this.tracks = tracks;
        this.ids = ids;
        this.clock = clock;
    }

    public Track upload(UUID ownerId, String title, String author,
                        String filename, long fileSize, InputStream content) {
        ValidatedTrack data = validator.validate(title, author, filename, fileSize);

        UUID id = ids.newId();
        String key = "audio/" + id + "." + data.format().name().toLowerCase(Locale.ROOT);

        storage.save(key, content);
        try {
            Resource saved = storage.read(key)
                    .orElseThrow(() -> new IllegalStateException("Файл не найден сразу после сохранения: " + key));
            BigDecimal duration = metadata.readDurationSeconds(saved, data.format());
            if (duration.signum() <= 0) {
                throw new ValidationException(Kind.UNSUPPORTED_FORMAT, "audio", "Unsupported audio file format.");
            }
            return tracks.save(new Track(id, ownerId, data.title(), data.author(),
                    duration, key, fileSize, data.format(), clock.now()));
        } catch (RuntimeException e) {
            try {
                storage.delete(key);
            } catch (RuntimeException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw e;
        }
    }

    public List<Track> list(UUID ownerId) {
        return tracks.findByOwnerIdOrderByUploadOrderDesc(ownerId);
    }

    public Track getOwned(UUID ownerId, UUID trackId) {
        Track track = tracks.findById(trackId).orElseThrow(TrackNotFoundException::new);
        if (!track.getOwnerId().equals(ownerId)) {
            throw new TrackAccessDeniedException();
        }
        return track;
    }

    @Transactional
    public Track updateMetadata(UUID ownerId, UUID trackId, String genre, String albumTitle) {
        Track track = getOwned(ownerId, trackId);

        String newGenre = genre == null ? null : metadataValidator.genre(genre);
        String newAlbum = albumTitle == null ? null : metadataValidator.albumTitle(albumTitle);

        if (genre != null) {
            track.changeGenre(newGenre);
        }
        if (albumTitle != null) {
            track.changeAlbumTitle(newAlbum);
        }
        return tracks.save(track);
    }

    /**
     * Устанавливает обложку трека (F_Library_14, F_Library_15).
     * Порядок: проверка, сохранение нового файла, обновление записи, удаление старого файла.
     * Если запись обновить не удалось, новый файл удаляется.
     */
    public Track setCover(UUID ownerId, UUID trackId, String filename, long fileSize, InputStream content) {
        Track track = getOwned(ownerId, trackId);

        BufferedInputStream image = new BufferedInputStream(content);
        ImageFormat format = validateImage(filename, fileSize, ImageValidator.peekHeader(image));

        String oldKey = track.getCoverKey();
        String newKey = "covers/" + ids.newId() + "." + format.extension();

        storage.save(newKey, image);
        try {
            if (tracks.updateCoverKey(trackId, newKey) == 0) {
                throw new TrackNotFoundException();   // трек удалили, пока загружалась обложка
            }
        } catch (RuntimeException e) {
            try {
                storage.delete(newKey);
            } catch (RuntimeException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw e;
        }

        if (oldKey != null) {
            deleteQuietly(oldKey);
        }
        track.changeCoverKey(newKey);
        return track;
    }

    // Если обложки нет, то NotFoundException (404), заглушка
    public TrackCover openCover(UUID ownerId, UUID trackId) {
        Track track = getOwned(ownerId, trackId);
        String key = track.getCoverKey();
        if (key == null) {
            throw new NotFoundException("cover", "Cover image not found.");
        }
        ImageFormat format = ImageFormat.fromFilename(key)
                .orElseThrow(() -> new StorageException("Unknown cover format: " + key, null));
        Resource image = storage.read(key)
                .orElseThrow(() -> new StorageException("Cover file is missing for track: " + trackId, null));
        return new TrackCover(image, format);
    }

    public TrackAudio openAudio(UUID ownerId, UUID trackId) {
        Track track = getOwned(ownerId, trackId);
        Resource audio = storage.read(track.getAudioKey())
                .orElseThrow(() -> new StorageException(
                        "Audio file is missing for track: " + trackId, null));
        return new TrackAudio(audio, track.getFormat());
    }

    @Transactional
    public void delete(UUID ownerId, UUID trackId) {
        Track track = getOwned(ownerId, trackId);
        tracks.delete(track);
        tracks.flush();

        if (track.getCoverKey() != null) {
            storage.delete(track.getCoverKey());
        }
        storage.delete(track.getAudioKey());
    }

    private ImageFormat validateImage(String filename, long fileSize, byte[] head) {
        try {
            return imageValidator.validate(filename, fileSize, head);
        } catch (InvalidImageException e) {
            throw switch (e.getReason()) {
                case MISSING -> new ValidationException(Kind.INVALID_FIELD, "image", "Select an image.");
                case EMPTY -> new ValidationException(Kind.INVALID_FIELD, "image", "The file is empty.");
                case UNSUPPORTED_FORMAT -> new ValidationException(Kind.UNSUPPORTED_FORMAT, "image",
                        "Unsupported image format. Use JPG or PNG.");
                case TOO_LARGE -> new ValidationException(Kind.FILE_TOO_LARGE, "image",
                        "Image size exceeds 10 MB.");
            };
        }
    }

    private void deleteQuietly(String key) {
        try {
            storage.delete(key);
        } catch (RuntimeException e) {
            log.atWarn().addKeyValue("exception_type", e.getClass().getName())
                    .log("Could not delete previous track cover");
        }
    }
}
