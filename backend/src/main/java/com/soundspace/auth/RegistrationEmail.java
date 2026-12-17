package com.soundspace.auth;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import org.hibernate.validator.internal.util.DomainNameUtil;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import java.util.regex.Pattern;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

@Target(FIELD)
@Retention(RUNTIME)
@Constraint(validatedBy = RegistrationEmail.Validator.class)
@interface RegistrationEmail {
    String message();

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    final class Validator implements ConstraintValidator<RegistrationEmail, String> {
        private static final String ATOM = "[a-z0-9!#$%&'*+/=?^_`{|}~\\x{80}-\\x{ffff}-]++";
        private static final String QUOTED_ATOM =
                "\"(?:[a-z0-9!#$%&'*.(),<>\\[\\]:; @+/=?^_`{|}~\\x{80}-\\x{ffff}-]|\\x5C{4}|\\x5C{3}\\x22)++\"";
        private static final String LOCAL_ATOM = "(?:" + ATOM + "|" + QUOTED_ATOM + ")";
        private static final Pattern LOCAL_PART =
                Pattern.compile(LOCAL_ATOM + "(?:\\." + LOCAL_ATOM + ")*+", Pattern.CASE_INSENSITIVE);

        @Override
        public boolean isValid(String email, ConstraintValidatorContext context) {
            if (email == null || email.isEmpty()) {
                return true;
            }

            int separator = email.lastIndexOf('@');
            return separator > 0
                    && LOCAL_PART.matcher(email).region(0, separator).matches()
                    && DomainNameUtil.isValidEmailDomainAddress(email.substring(separator + 1));
        }
    }
}
