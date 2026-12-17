package com.soundspace.auth;

import com.soundspace.auth.RegistrationController.RegistrationRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class RegistrationRequestTest {
    private static ValidatorFactory validators;

    @BeforeAll
    static void openValidatorFactory() {
        validators = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validators.close();
    }

    @ParameterizedTest
    @ValueSource(ints = {64, 65, 100, 8_192})
    void acceptsLongEmailLocalParts(int length) {
        var request = new RegistrationRequest("1".repeat(length) + "@e.com", "User", "password");

        assertThat(validators.getValidator().validateProperty(request, "email")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "invalid-email", "@e.com", "user..name@e.com", "user@@e.com", "user@-e.com"})
    void rejectsMalformedEmailAddresses(String email) {
        var request = new RegistrationRequest(email, "User", "password");

        assertThat(validators.getValidator().validateProperty(request, "email"))
                .extracting(ConstraintViolation::getMessage)
                .containsOnly("Invalid email address.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\u00A0\u00A0", " \u00A0\t", "\u202F\u2007"})
    void rejectsNamesMadeOnlyOfWhitespace(String name) {
        var request = new RegistrationRequest("user@example.test", name, "password");

        assertThat(validators.getValidator().validateProperty(request, "name"))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("Enter your name.");
    }

    @Test
    void acceptsNamesWithContentAndAnInternalNonBreakingSpace() {
        var request = new RegistrationRequest("user@example.test", "Анна\u00A0Мария", "password");

        assertThat(validators.getValidator().validateProperty(request, "name")).isEmpty();
        assertThat(request.name()).isEqualTo("Анна\u00A0Мария");
    }
}
