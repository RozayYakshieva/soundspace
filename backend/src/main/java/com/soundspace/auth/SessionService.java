package com.soundspace.auth;

import com.soundspace.common.IClock;
import com.soundspace.common.ITokenGenerator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

@Service
class SessionService {
    static final Duration LIFETIME = Duration.ofDays(7);

    private final UserAccountRepository accounts;
    private final PasswordEncoder passwords;
    private final SessionRepository sessions;
    private final ITokenGenerator tokens;
    private final IClock clock;
    private final String dummyPasswordHash;

    SessionService(UserAccountRepository accounts, PasswordEncoder passwords, SessionRepository sessions,
                   ITokenGenerator tokens, IClock clock) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.sessions = sessions;
        this.tokens = tokens;
        this.clock = clock;
        this.dummyPasswordHash = passwords.encode("unused-password");
    }

    Optional<IssuedSession> login(String email, String password, Consumer<UUID> onCredentialsVerified) {
        if (email == null || password == null || email.isBlank() || email.indexOf('\0') >= 0) {
            return Optional.empty();
        }

        Optional<UserAccount> account = accounts.findByEmailIgnoringCase(email.strip());
        String passwordHash = account.map(UserAccount::passwordHash).orElse(dummyPasswordHash);
        if (!passwords.matches(password, passwordHash) || account.isEmpty()) {
            return Optional.empty();
        }

        UUID userId = account.get().id();
        onCredentialsVerified.accept(userId);
        String token = tokens.newToken();
        sessions.insert(hash(token), userId, clock.now().plus(LIFETIME));
        return Optional.of(new IssuedSession(userId, token));
    }

    record IssuedSession(UUID userId, String token) {
        @Override
        public String toString() {
            return "IssuedSession[userId=" + userId + ", token=[redacted]]";
        }
    }

    Optional<AuthenticatedSession> authenticate(String token) {
        String tokenHash = hash(token);
        return sessions.findActiveUserId(tokenHash, clock.now())
                .map(userId -> new AuthenticatedSession(userId, tokenHash));
    }

    Optional<CurrentSession> currentSession(AuthenticatedSession session) {
        Instant now = clock.now();
        return sessions.findActiveDetails(session.tokenHash(), now)
                .map(details -> {
                    Instant expiresAt = details.getExpiresAt();
                    return new CurrentSession(details.getUserId(), details.getEmail(), details.getName(),
                            expiresAt.minus(LIFETIME).toEpochMilli(), expiresAt.toEpochMilli(), now.toEpochMilli());
                });
    }

    record CurrentSession(UUID userId, String email, String name, long issuedAt, long expiresAt, long serverTime) {
    }

    void logout(AuthenticatedSession session) {
        sessions.revoke(session.tokenHash());
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    record AuthenticatedSession(UUID userId, String tokenHash) {
    }
}
