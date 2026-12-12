package com.soundspace.common.stub;

import com.soundspace.common.ApiErrors;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class AuthenticationRequiredHandler {

    @ExceptionHandler(AuthenticationRequiredException.class)
    ResponseEntity<ApiErrors> authRequired(AuthenticationRequiredException e) {
        return ResponseEntity.status(401).body(ApiErrors.of("auth", "Требуется вход в систему"));
    }
}
