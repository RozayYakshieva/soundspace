
package com.soundspace.auth;

import com.soundspace.logging.OperationLogContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.hibernate.validator.constraints.CodePointLength;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
class RegistrationController {
    private static final String INVALID_EMAIL = "Некорректный адрес электронной почты";
    private static final String PASSWORD_TOO_SHORT = "Пароль должен содержать не менее 8 символов";
    private final RegistrationService registration;

    RegistrationController(RegistrationService registration) {
        this.registration = registration;
    }

    @PostMapping("/api/v1/auth/register")
    ResponseEntity<?> register(@Valid @RequestBody RegistrationRequest request, HttpServletRequest servletRequest) {
        var userId = registration.register(request.email(), request.name(), request.password());
        if (userId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new RegistrationErrors(Map.of("email", "Адрес уже зарегистрирован")));
        }
        OperationLogContext.identifyUser(servletRequest, userId.get());
        OperationLogContext.identifyObject(servletRequest, userId.get());
        return ResponseEntity.status(HttpStatus.CREATED).body(new RegisteredUser(userId.get()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<RegistrationErrors> invalidRegistration(MethodArgumentNotValidException exception) {
        Map<String, String> errors = new HashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return ResponseEntity.unprocessableContent().body(new RegistrationErrors(errors));
    }

    record RegistrationRequest(
            @NotBlank(message = INVALID_EMAIL)
            @Email(message = INVALID_EMAIL)
            String email,
            @NotBlank(message = "Введите имя")
            @Pattern(regexp = "[^\\x00]*", message = "Введите корректное имя")
            String name,
            @NotNull(message = PASSWORD_TOO_SHORT)
            @CodePointLength(min = 8, message = PASSWORD_TOO_SHORT)
            @CodePointLength(max = 20, message = "Пароль не должен превышать 20 символов")
            String password
    ) {
        RegistrationRequest {
            email = email == null ? null : email.strip();
            if (name != null) {
                boolean onlyWhitespace = name.codePoints().allMatch(codePoint ->
                        Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint));
                name = onlyWhitespace ? "" : name.strip();
            }
        }
    }

    record RegisteredUser(UUID id) {
    }

    record RegistrationErrors(Map<String, String> errors) {
    }
}
