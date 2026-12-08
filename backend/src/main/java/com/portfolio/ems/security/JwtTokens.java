package com.portfolio.ems.security;

import com.portfolio.ems.auth.UserAccount;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.stereotype.Component;
import javax.crypto.spec.SecretKeySpec;
import java.time.*;
import java.util.*;

@Component
public class JwtTokens {
    private static final String ISSUER = "ems";
    private static final String AUDIENCE = "ems-api";
    public static final long LIFETIME_SECONDS = 900;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public JwtTokens(@Value("${ems.jwt-key}") String configuredKey) {
        var secret = signingKey(configuredKey);
        encoder = new NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableSecret<>(secret));
        var nimbus = NimbusJwtDecoder.withSecretKey(secret).macAlgorithm(MacAlgorithm.HS256).build();
        nimbus.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(ISSUER),
                new JwtClaimValidator<List<String>>("aud", values -> values != null && values.contains(AUDIENCE)),
                new JwtClaimValidator<Instant>("exp", Objects::nonNull)));
        decoder = nimbus;
    }

    public static SecretKeySpec signingKey(String configuredKey) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(configuredKey);
        } catch (IllegalArgumentException error) {
            throw new IllegalStateException("JWT_KEY must be a base64-encoded random key.", error);
        }
        Set<Byte> distinctBytes = new HashSet<>();
        for (byte value : key) distinctBytes.add(value);
        if (key.length < 32 || distinctBytes.size() < 16) {
            throw new IllegalStateException("Generate JWT_KEY with openssl rand -base64 32.");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    public String issue(UserAccount account) {
        var now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(ISSUER).audience(List.of(AUDIENCE))
                .subject(account.id.toString()).issuedAt(now).expiresAt(now.plusSeconds(LIFETIME_SECONDS))
                .claim("ver", account.tokenVersion).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    public Jwt decode(String token) {
        return decoder.decode(token);
    }
}
