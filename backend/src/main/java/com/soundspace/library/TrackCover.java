package com.soundspace.library;

import com.soundspace.common.ImageFormat;
import org.springframework.core.io.Resource;

// Файл обложки трека и его формат (для Content-Type)
public record TrackCover(Resource resource, ImageFormat format) {
}