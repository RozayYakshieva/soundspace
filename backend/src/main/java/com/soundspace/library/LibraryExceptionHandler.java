package com.soundspace.library;

import com.soundspace.common.ApiErrors;
import com.soundspace.storage.StorageException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.http.MediaType;

@RestControllerAdvice
class LibraryExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(LibraryExceptionHandler.class);

    @ExceptionHandler(ValidationException.class)
    ResponseEntity<ApiErrors> validation(ValidationException e) {
        int status = switch (e.getKind()) {
            case INVALID_FIELD -> 422;
            case UNSUPPORTED_FORMAT -> 415;
            case FILE_TOO_LARGE -> 413;
        };
        return ResponseEntity.status(status).body(ApiErrors.of(e.getField(), e.getMessage()));
    }

    // Лимит Spring (50MB) чуть больше нашего (50 000 000 байт); всё, что больше, ловится здесь
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiErrors> tooLarge(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(413).body(ApiErrors.of("audio", "Размер файла превышает 50 МБ"));
    }

    @ExceptionHandler(StorageException.class)
    ResponseEntity<ApiErrors> storage(StorageException e) {
        log.error("Ошибка файлового хранилища", e);
        return ResponseEntity.status(500).body(ApiErrors.of("server", "Внутренняя ошибка сервера"));
    }

    @ExceptionHandler(TrackNotFoundException.class)
    ResponseEntity<ApiErrors> notFound(TrackNotFoundException e) {
        return ResponseEntity.status(404)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiErrors.of("track", "Трек не найден"));
    }

    @ExceptionHandler(TrackAccessDeniedException.class)
    ResponseEntity<ApiErrors> forbidden(TrackAccessDeniedException e) {
        return ResponseEntity.status(403)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiErrors.of("track", "Нет доступа к треку"));
    }

}
