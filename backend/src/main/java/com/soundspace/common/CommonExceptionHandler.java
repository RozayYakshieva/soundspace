package com.soundspace.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class CommonExceptionHandler {

    @ExceptionHandler(InvalidImageException.class)
    ResponseEntity<ApiErrors> invalidImage(InvalidImageException exception) {
        return switch (exception.getReason()) {
            case MISSING -> ResponseEntity.unprocessableContent().body(ApiErrors.of("image", "Select an image."));
            case EMPTY -> ResponseEntity.unprocessableContent().body(ApiErrors.of("image", "The file is empty."));
            case UNSUPPORTED_FORMAT -> ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                    .body(ApiErrors.of("image", InvalidImageException.INVALID_FORMAT_OR_SIZE));
            case TOO_LARGE -> ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                    .body(ApiErrors.of("image", InvalidImageException.INVALID_FORMAT_OR_SIZE));
        };
    }

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<ApiErrors> notFound(NotFoundException e) {
        return ResponseEntity.status(404)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiErrors.of(e.getField(), e.getMessage()));
    }

    @ExceptionHandler(ForbiddenException.class)
    ResponseEntity<ApiErrors> forbidden(ForbiddenException e) {
        return ResponseEntity.status(403)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiErrors.of(e.getField(), e.getMessage()));
    }
}
