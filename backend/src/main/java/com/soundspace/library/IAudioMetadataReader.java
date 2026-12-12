package com.soundspace.library;

import org.springframework.core.io.Resource;

import java.math.BigDecimal;

public interface IAudioMetadataReader {

    /** Длительность в секундах. Бросает ValidationException, если файл не читается как аудио. */
    BigDecimal readDurationSeconds(Resource audio, AudioFormat format);
}
