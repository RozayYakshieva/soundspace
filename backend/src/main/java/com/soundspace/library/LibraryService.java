package com.soundspace.library;

import com.soundspace.common.IClock;
import com.soundspace.common.IIdGenerator;
import com.soundspace.storage.FileStorage;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.soundspace.library.ValidationException.Kind.UNSUPPORTED_FORMAT;

@Service
public class LibraryService {

    private final TrackUploadValidator validator;
    private final FileStorage storage;
    private final IAudioMetadataReader metadata;
    private final TrackRepository tracks;
    private final IIdGenerator ids;
    private final IClock clock;

    public LibraryService(TrackUploadValidator validator, FileStorage storage,
                          IAudioMetadataReader metadata, TrackRepository tracks,
                          IIdGenerator ids, IClock clock) {
        this.validator = validator;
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
                throw new ValidationException(UNSUPPORTED_FORMAT, "audio", "Неподдерживаемый формат файла");
            }
            return tracks.save(new Track(id, ownerId, data.title(), data.author(),
                    duration, key, fileSize, data.format(), clock.now()));
        } catch (RuntimeException e) {
            // Не удалось сохранить сведения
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
}
