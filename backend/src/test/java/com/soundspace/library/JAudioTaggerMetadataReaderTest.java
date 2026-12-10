package com.soundspace.library;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class JAudioTaggerMetadataReaderTest {

    private final JAudioTaggerMetadataReader reader = new JAudioTaggerMetadataReader();

    @Test
    void readsDurationOfWav() throws IOException {
        // 8000 кадров при 8000 Гц = 1 секунда тишины
        var javaFormat = new javax.sound.sampled.AudioFormat(8000f, 8, 1, true, false);
        var stream = new AudioInputStream(new ByteArrayInputStream(new byte[8000]), javaFormat, 8000);
        var out = new ByteArrayOutputStream();
        AudioSystem.write(stream, AudioFileFormat.Type.WAVE, out);

        BigDecimal duration = reader.readDurationSeconds(new ByteArrayResource(out.toByteArray()), AudioFormat.WAV);

        assertEquals(1.0, duration.doubleValue(), 0.05);
    }

    @Test
    void garbageIsRejectedAsUnsupportedFormat() {
        ByteArrayResource garbage = new ByteArrayResource("это не аудио".getBytes());

        ValidationException e = assertThrows(ValidationException.class,
                () -> reader.readDurationSeconds(garbage, AudioFormat.MP3));

        assertEquals(ValidationException.Kind.UNSUPPORTED_FORMAT, e.getKind());
    }
}
