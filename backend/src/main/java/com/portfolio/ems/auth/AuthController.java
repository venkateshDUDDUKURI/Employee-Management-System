package com.portfolio.ems.auth;

import com.portfolio.ems.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.Duration;
import static com.portfolio.ems.auth.AuthDtos.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    public static final String COOKIE = "ems_refresh";
    private final AuthService auth;
    private final AccountService accounts;
    private final boolean secureCookie;

    public AuthController(AuthService auth, AccountService accounts, @Value("${ems.secure-cookie}") boolean secureCookie) {
        this.auth = auth;
        this.accounts = accounts;
        this.secureCookie = secureCookie;
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Access> login(@Valid @RequestBody Login input, HttpServletRequest request) {
        return session(auth.login(input, request.getRemoteAddr()));
    }

    @PostMapping("/refresh")
    ResponseEntity<Access> refresh(@CookieValue(name = COOKIE, required = false) String token) {
        return session(auth.rotate(token));
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@CookieValue(name = COOKIE, required = false) String token) {
        auth.logout(token);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie("", 0)).build();
    }

    @GetMapping("/me")
    ResponseEntity<CurrentUser> me(@AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(user);
    }

    @PostMapping(path = "/change-password", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<PasswordResult> changePassword(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody ChangePassword input) {
        accounts.changePassword(user, input);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie("", 0))
                .body(new PasswordResult("Password changed. Sign in again."));
    }

    private ResponseEntity<Access> session(Session session) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie(session.refreshToken(), session.cookieSeconds())).body(session.access());
    }

    private String cookie(String token, long seconds) {
        return ResponseCookie.from(COOKIE, token).httpOnly(true).secure(secureCookie).sameSite("Strict")
                .path("/api/v1/auth").maxAge(Duration.ofSeconds(seconds)).build().toString();
    }
}
