package com.soundspace.auth;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface SessionRepository extends Repository<UserSession, String> {
    interface SessionDetails {
        UUID getUserId();
        String getEmail();
        String getName();
        Instant getExpiresAt();
    }

    @Query("""
            select account.id as userId, account.email as email, account.name as name, session.expiresAt as expiresAt
            from UserSession session, UserAccount account
            where account.id = session.userId and session.tokenHash = :tokenHash and session.expiresAt > :now
            """)
    Optional<SessionDetails> findActiveDetails(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO sessions (token_hash, user_id, expires_at)
            VALUES (:tokenHash, :userId, :expiresAt)
            """, nativeQuery = true)
    void insert(
            @Param("tokenHash") String tokenHash,
            @Param("userId") UUID userId,
            @Param("expiresAt") Instant expiresAt
    );

    @Query("""
            select session.userId from UserSession session
            where session.tokenHash = :tokenHash and session.expiresAt > :now
            """)
    Optional<UUID> findActiveUserId(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    @Modifying
    @Transactional
    @Query("delete from UserSession session where session.tokenHash = :tokenHash")
    void revoke(@Param("tokenHash") String tokenHash);
}
