package com.portfolio.ems.auth;

import com.portfolio.ems.audit.AuditService;
import com.portfolio.ems.common.*;
import com.portfolio.ems.security.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    @Test
    void treatsUnknownAndWrongCredentialsIdentically() {
        var users = mock(UserRepository.class);
        var tokens = mock(RefreshRepository.class);
        var audit = mock(AuditService.class);
        var passwords = mock(PasswordEncoder.class);
        var jwt = mock(JwtTokens.class);
        when(passwords.encode(anyString())).thenReturn("computed-dummy-hash");
        when(users.findPasswordHash("known@example.test")).thenReturn(Optional.of("stored-test-hash"));
        var service = new AuthService(users, tokens, audit, passwords, jwt, new LoginThrottle(), mock(DatabaseLocks.class));

        var unknown = assertThrows(ApiException.class, () -> service.login(new AuthDtos.Login("Unknown@Example.Test", "synthetic fixture"), "local"));
        var incorrect = assertThrows(ApiException.class, () -> service.login(new AuthDtos.Login("Known@Example.Test", "synthetic fixture"), "local"));
        assertEquals(unknown.getMessage(), incorrect.getMessage());
        assertEquals("UNAUTHENTICATED", incorrect.code);
        verify(passwords).matches("synthetic fixture", "computed-dummy-hash");
        verify(passwords).matches("synthetic fixture", "stored-test-hash");
        verify(audit, times(2)).record(null, "LOGIN_FAILED", "AUTH", null, "Rejected a login attempt.");
        verifyNoInteractions(tokens, jwt);
    }
}
