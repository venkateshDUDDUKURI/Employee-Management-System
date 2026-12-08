package com.portfolio.ems.auth;

import com.portfolio.ems.audit.AuditService;
import com.portfolio.ems.common.*;
import com.portfolio.ems.security.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import static com.portfolio.ems.auth.AuthDtos.*;

@Service
public class AuthService {
    private final UserRepository users;
    private final RefreshRepository refresh;
    private final AuditService audit;
    private final PasswordEncoder passwords;
    private final JwtTokens jwt;
    private final LoginThrottle throttle;
    private final DatabaseLocks locks;
    private final SecureRandom random = new SecureRandom();
    private final String unavailablePassword;

    public AuthService(UserRepository users, RefreshRepository refresh, AuditService audit,
                       PasswordEncoder passwords, JwtTokens jwt, LoginThrottle throttle, DatabaseLocks locks) {
        this.users = users;
        this.refresh = refresh;
        this.audit = audit;
        this.passwords = passwords;
        this.jwt = jwt;
        this.throttle = throttle;
        this.locks = locks;
        unavailablePassword = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, noRollbackFor = ApiException.class)
    public Session login(Login input, String address) {
        String email = Inputs.normalizedEmail(input.email());
        try {
            throttle.attempt(email, address);
        } catch (ApiException error) {
            audit.record(null, "LOGIN_THROTTLED", "AUTH", null, "Throttled a login attempt.");
            throw error;
        }

        // Hash verification occurs before acquiring the shared database lock.
        String hash = users.findPasswordHash(email).orElse(unavailablePassword);
        boolean verified = PasswordPolicy.validLengthForBcrypt(input.password()) && passwords.matches(input.password(), hash);
        locks.accountState();
        var account = verified ? users.findByEmail(email).orElse(null) : null;
        if (!verified || account == null || !hash.equals(account.passwordHash) || !AccountService.canAuthenticate(account)) {
            audit.record(null, "LOGIN_FAILED", "AUTH", null, "Rejected a login attempt.");
            throw ApiException.unauthorized();
        }
        throttle.success(email, address);
        audit.record(account.id, "LOGIN_SUCCEEDED", "AUTH", account.id, "Authenticated an account.");
        return issue(account, UUID.randomUUID().toString(), Instant.now().plus(Duration.ofDays(7))).session();
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Session rotate(String opaque) {
        locks.accountState();
        var token = lookup(opaque).orElseThrow(ApiException::unauthorized);
        var now = Instant.now();
        if (token.revokedAt != null) {
            if (token.replacedBy != null && token.expiresAt.isAfter(now)) {
                refresh.revokeFamily(token.familyId, now);
                audit.record(token.user.id, "REFRESH_REPLAY", "AUTH", token.user.id, "Revoked a reused refresh session.");
            }
            throw ApiException.unauthorized();
        }
        if (!token.expiresAt.isAfter(now) || !AccountService.canAuthenticate(token.user)) throw ApiException.unauthorized();
        var replacement = issue(token.user, token.familyId, token.expiresAt);
        token.revokedAt = now;
        token.replacedBy = replacement.token();
        return replacement.session();
    }

    @Transactional
    public void logout(String opaque) {
        locks.accountState();
        lookup(opaque).ifPresent(token -> refresh.revokeFamily(token.familyId, Instant.now()));
    }

    private Optional<RefreshToken> lookup(String opaque) {
        return opaque == null || !opaque.matches("[A-Za-z0-9_-]{43}")
                ? Optional.empty() : refresh.findByTokenHash(hash(opaque));
    }

    private record Issued(Session session, RefreshToken token) {}

    private Issued issue(UserAccount user, String family, Instant expires) {
        byte[] entropy = new byte[32];
        random.nextBytes(entropy);
        String opaque = Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
        var token = new RefreshToken();
        token.user = user;
        token.tokenHash = hash(opaque);
        token.familyId = family;
        token.expiresAt = expires;
        token.createdAt = Instant.now();
        refresh.save(token);
        return new Issued(new Session(new Access(jwt.issue(user), JwtTokens.LIFETIME_SECONDS, AccountService.identity(user)),
                opaque, Math.max(1, Duration.between(token.createdAt, expires).toSeconds())), token);
    }

    static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }
}
