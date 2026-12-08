package com.portfolio.ems.common;

import java.util.Locale;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.Validation;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class Inputs {
    private Inputs() {}

    public record EmailAddress(@NotBlank @Email @Size(max = 254) String email) {}
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    public static String normalizedEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public static String verifiedEmail(String email) {
        String normalized = normalizedEmail(email);
        if (!VALIDATOR.validate(new EmailAddress(normalized)).isEmpty()) {
            throw ApiException.bad("Enter a valid email address.");
        }
        return normalized;
    }

    public static String nullableText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
