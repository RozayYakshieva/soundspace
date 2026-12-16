package com.soundspace.library;

import com.soundspace.storage.StorageException;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.audio.exceptions.CannotReadException;
import org.jaudiotagger.audio.exceptions.InvalidAudioFrameException;
import org.jaudiotagger.audio.exceptions.ReadOnlyFileException;
import org.jaudiotagger.tag.TagException;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

import static com.soundspace.library.ValidationException.Kind.UNSUPPORTED_FORMAT;

@Component
public class JAudioTaggerMetadataReader implements IAudioMetadataReader {

    @Override
    public BigDecimal readDurationSeconds(Resource audio, AudioFormat format) {
        Path tmp = null;
        try {
            tmp = Files.createTempFile("audio-", "." + format.name().toLowerCase(Locale.ROOT));
            try (InputStream in = audio.getInputStream()) {
                Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            }
            AudioFile file = AudioFileIO.read(tmp.toFile());
            double seconds = file.getAudioHeader().getPreciseTrackLength();
            // Без округления: любая положительная конечная длина корректна
            if (!Double.isFinite(seconds) || seconds <= 0) {
                throw new ValidationException(UNSUPPORTED_FORMAT, "audio", "Unsupported audio file format.");
            }
            return BigDecimal.valueOf(seconds);
        } catch (CannotReadException | TagException | ReadOnlyFileException | InvalidAudioFrameException e) {

            // Расширение .mp3, а внутри не аудио => неподдерживаемый формат
            throw new ValidationException(UNSUPPORTED_FORMAT, "audio", "Unsupported audio file format.");
        } catch (IOException e) {
            throw new StorageException("Не удалось прочитать аудиофайл", e);
        } finally {
            if (tmp != null) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignored) {
                    // временный файл не критичен
                }
            }
        }
    }
}
