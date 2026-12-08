package com.portfolio.ems.security;

import com.portfolio.ems.common.ApiException;
import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {
    private PasswordPolicy() {}

    public static boolean validLengthForBcrypt(String password) {
        return password != null && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public static void validate(String password) {
        if (!validLengthForBcrypt(password) || password.codePointCount(0, password.length()) < 12 || password.isBlank()) {
            throw ApiException.bad("Use at least 12 characters and at most 72 UTF-8 bytes for the password.");
        }
    }
}
