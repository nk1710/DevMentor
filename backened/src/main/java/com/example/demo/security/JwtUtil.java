package com.example.demo.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    private SecretKey key;

    @PostConstruct
    public void init() {
        String s = secret == null ? "" : secret.trim();
        String lower = s.toLowerCase();
        if (s.length() < 32 || s.startsWith("${") || lower.startsWith("change-")
                || lower.contains("change-me") || lower.contains("local-dev-secret")) {
            throw new IllegalStateException(
                "JWT_SECRET must be a random value of at least 32 characters (not a placeholder)");
        }
        key = Keys.hmacShaKeyFor(s.getBytes(StandardCharsets.UTF_8));
    }

    public long getExpirationMs() { return expiration; }

    public String generateToken(Long id, String email, String role) {
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .claim("id", id)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(key)
                .compact();
    }

    public Optional<AuthPrincipal> parse(String token) {
        // Reject non-canonical encodings (e.g. a dangling base64 character the decoder would ignore).
        if (token == null || token.length() > 4096 || !token.matches("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")) {
            return Optional.empty();
        }
        for (String part : token.split("\\.")) {
            if (part.length() % 4 == 1) return Optional.empty();
        }
        try {
            Claims c = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            Number id = c.get("id", Number.class);
            String role = c.get("role", String.class);
            if (id == null || role == null || c.getSubject() == null) return Optional.empty();
            return Optional.of(new AuthPrincipal(id.longValue(), c.getSubject(), role));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
