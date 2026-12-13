package com.soundspace.library;

import org.springframework.core.io.Resource;

/** Аудиофайл трека и его формат (для заголовка Content-Type) */
public record TrackAudio(Resource resource, AudioFormat format) {
}
