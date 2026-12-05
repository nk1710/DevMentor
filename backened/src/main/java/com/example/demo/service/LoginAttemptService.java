package com.example.demo.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Locks an account for 15 minutes after 5 failed logins (protects against password guessing). */
@Service
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final long LOCK_MS = 15 * 60 * 1000L;

    private record Attempts(int failures, long firstFailureAt, long lockedUntil) {}

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    private static String key(String role, String email) { return role + ":" + email; }

    public long lockedForSeconds(String role, String email) {
        Attempts a = attempts.get(key(role, email));
        if (a == null) return 0;
        long left = a.lockedUntil() - System.currentTimeMillis();
        return left > 0 ? (left + 999) / 1000 : 0;
    }

    public void failed(String role, String email) {
        long now = System.currentTimeMillis();
        attempts.compute(key(role, email), (k, a) -> {
            if (a == null || now - a.firstFailureAt() > LOCK_MS) return new Attempts(1, now, 0);
            int f = a.failures() + 1;
            return new Attempts(f, a.firstFailureAt(), f >= MAX_FAILURES ? now + LOCK_MS : a.lockedUntil());
        });
    }

    public void succeeded(String role, String email) {
        attempts.remove(key(role, email));
    }

    @Scheduled(fixedRate = 600_000)
    public void evict() {
        long now = System.currentTimeMillis();
        attempts.entrySet().removeIf(e ->
                now - e.getValue().firstFailureAt() > LOCK_MS && now > e.getValue().lockedUntil());
    }

    public void reset() { attempts.clear(); }
}
