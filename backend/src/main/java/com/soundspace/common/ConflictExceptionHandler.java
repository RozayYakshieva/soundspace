package com.soundspace.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ConflictExceptionHandler {
    @ExceptionHandler(ConflictException.class)
    ResponseEntity<ApiErrors> conflict(ConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiErrors.of(exception.field(), exception.getMessage()));
    }
}
