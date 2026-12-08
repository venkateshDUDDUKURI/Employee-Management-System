package com.portfolio.ems.security;

import com.portfolio.ems.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.time.*;
import java.util.*;

@Component
public class LoginThrottle {
    private static final int MAX_KEYS = 10_000;
    private static final int MAX_ATTEMPTS = 8;
    private static final Duration WINDOW = Duration.ofMinutes(5);
    private final Map<Key, Window> attempts = new HashMap<>();
    private record Key(String account, String address) {}
    private record Window(Instant until, int count) {}

    public synchronized void attempt(String account, String address) {
        var now = Instant.now();
        var key = new Key(account, address);
        var window = attempts.get(key);
        if (window != null && window.until().isAfter(now)) {
            if (window.count() >= MAX_ATTEMPTS) throw limited();
            attempts.put(key, new Window(window.until(), window.count() + 1));
            return;
        }
        if (window == null && attempts.size() >= MAX_KEYS) {
            attempts.values().removeIf(value -> !value.until().isAfter(now));
            if (attempts.size() >= MAX_KEYS) throw limited();
        }
        attempts.put(key, new Window(now.plus(WINDOW), 1));
    }

    public synchronized void success(String account, String address) {
        attempts.remove(new Key(account, address));
    }

    private ApiException limited() {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many sign-in attempts. Try again in a few minutes.");
    }
}
