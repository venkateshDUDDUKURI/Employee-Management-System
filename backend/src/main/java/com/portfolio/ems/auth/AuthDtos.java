package com.portfolio.ems.auth;

import jakarta.validation.constraints.*;
import com.portfolio.ems.security.CurrentUser;

public final class AuthDtos {
    private AuthDtos() {}

    public record Login(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 256) String password) {}
    public record ChangePassword(@NotBlank @Size(max = 256) String currentPassword,
                                 @NotBlank @Size(max = 72) String newPassword) {}
    public record PasswordResult(String message) {}
    public record Access(String accessToken, long expiresIn, CurrentUser user) {}
    public record Session(Access access, String refreshToken, long cookieSeconds) {}
    public record Provision(@NotBlank @Size(max = 254) String email, @NotNull Role role,
                            @Positive Long employeeId, @NotBlank @Size(max = 72) String temporaryPassword) {}
    public record ChangeAccount(@NotNull Role role, @NotNull Boolean enabled, @NotNull @PositiveOrZero Long version) {}
    public record Reset(@NotBlank @Size(max = 72) String temporaryPassword, @NotNull @PositiveOrZero Long version) {}
    public record Account(long id, String email, Role role, boolean enabled, Long employeeId,
                          boolean mustChangePassword, long version) {}
}
