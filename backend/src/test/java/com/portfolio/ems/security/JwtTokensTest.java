package com.portfolio.ems.security;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.*;
import com.portfolio.ems.auth.UserAccount;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class JwtTokensTest {
    private final byte[] key = new SecureRandom().generateSeed(32);
    private final JwtTokens tokens = new JwtTokens(Base64.getEncoder().encodeToString(key));

    @Test
    void roundTripUsesMinimalClaims() {
        var user = new UserAccount();
        user.id = 42L;
        user.tokenVersion = 7;
        var jwt = tokens.decode(tokens.issue(user));
        assertEquals("42", jwt.getSubject());
        assertEquals(7, ((Number) jwt.getClaim("ver")).intValue());
        assertFalse(jwt.hasClaim("email"));
        assertEquals(900, jwt.getExpiresAt().getEpochSecond() - jwt.getIssuedAt().getEpochSecond());
    }

    @Test
    void rejectsBadSignatureIssuerAudienceAndExpiredToken() throws Exception {
        var future = Instant.now().plusSeconds(120);
        String valid = signed("ems", "ems-api", future, key);
        assertEquals("42", tokens.decode(valid).getSubject());
        assertThrows(JwtException.class, () -> tokens.decode(signed("other", "ems-api", future, key)));
        assertThrows(JwtException.class, () -> tokens.decode(signed("ems", "other", future, key)));
        assertThrows(JwtException.class, () -> tokens.decode(signed("ems", "ems-api", Instant.now().minusSeconds(1), key)));
        assertThrows(JwtException.class, () -> tokens.decode(signed("ems", "ems-api", future, new SecureRandom().generateSeed(32))));
        assertThrows(JwtException.class, () -> tokens.decode("invalid.jwt.token"));
        assertThrows(IllegalStateException.class, () -> new JwtTokens(Base64.getEncoder().encodeToString(new byte[32])));
    }

    @Test
    void checksBcryptByteLimitAndThrottlesPerAccountAndAddress() {
        assertDoesNotThrow(() -> PasswordPolicy.validate("a".repeat(72)));
        assertDoesNotThrow(() -> PasswordPolicy.validate("é".repeat(36)));
        assertThrows(RuntimeException.class, () -> PasswordPolicy.validate("é".repeat(37)));
        assertThrows(RuntimeException.class, () -> PasswordPolicy.validate("a".repeat(11)));
        var throttle = new LoginThrottle();
        for (int attempt = 0; attempt < 8; attempt++) throttle.attempt("test@example.test", "127.0.0.1");
        assertThrows(com.portfolio.ems.common.ApiException.class, () -> throttle.attempt("test@example.test", "127.0.0.1"));
        assertDoesNotThrow(() -> throttle.attempt("test@example.test", "127.0.0.2"));
        throttle.success("test@example.test", "127.0.0.1");
        assertDoesNotThrow(() -> throttle.attempt("test@example.test", "127.0.0.1"));
    }

    private String signed(String issuer, String audience, Instant expiration, byte[] signingKey) throws Exception {
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder()
                .subject("42").issuer(issuer).audience(audience).expirationTime(Date.from(expiration)).build());
        jwt.sign(new MACSigner(signingKey));
        return jwt.serialize();
    }
}
