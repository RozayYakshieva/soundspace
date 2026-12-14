package com.soundspace.library;

import com.soundspace.common.ApiErrors;
import com.soundspace.common.InvalidImageException;
import com.soundspace.storage.StorageException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class LibraryExceptionHandler {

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

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiErrors> tooLarge(MaxUploadSizeExceededException e, HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path.startsWith(request.getContextPath() + "/api/v1/playlists/") && path.endsWith("/cover")) {
            return ResponseEntity.status(413)
                    .body(ApiErrors.of("image", InvalidImageException.INVALID_FORMAT_OR_SIZE));
        }
        boolean trackCover = path.startsWith("/api/v1/tracks/") && path.endsWith("/cover");
        if (trackCover) {
            return ResponseEntity.status(413).body(ApiErrors.of("image", "Размер изображения превышает 10 МБ"));
        }
        return ResponseEntity.status(413).body(ApiErrors.of("audio", "Размер файла превышает 50 МБ"));
    }

    @ExceptionHandler(StorageException.class)
    ResponseEntity<ApiErrors> storage(StorageException e) {
        log.error("Ошибка файлового хранилища", e);
        return ResponseEntity.status(500).body(ApiErrors.of("server", "Внутренняя ошибка сервера"));
    }
}
