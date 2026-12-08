package com.certtracker.config;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthTokenService {

    public record AuthSession(String email, String role, Instant expiresAt) {
    }

    private static final long TOKEN_TTL_HOURS = 12;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, AuthSession> sessions = new ConcurrentHashMap<>();

    public String issueToken(String email, String role) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, new AuthSession(
                email.toLowerCase(),
                role != null ? role.toUpperCase() : "USER",
                Instant.now().plus(TOKEN_TTL_HOURS, ChronoUnit.HOURS)
        ));
        return token;
    }

    public Optional<AuthSession> validateToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        AuthSession session = sessions.get(token);
        if (session == null) {
            return Optional.empty();
        }
        if (session.expiresAt().isBefore(Instant.now())) {
            sessions.remove(token);
            return Optional.empty();
        }
        return Optional.of(session);
    }

    public void revokeToken(String token) {
        if (token != null && !token.isBlank()) {
            sessions.remove(token);
        }
    }

    public void revokeAllForEmail(String email) {
        if (email == null) {
            return;
        }
        String normalized = email.trim().toLowerCase();
        sessions.entrySet().removeIf(entry -> normalized.equals(entry.getValue().email()));
    }
}
