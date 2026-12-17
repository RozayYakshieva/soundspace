package com.soundspace.auth;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface UserAccountRepository extends Repository<UserAccount, UUID> {
    @Query("select account from UserAccount account where lower(account.email) = lower(:email)")
    Optional<UserAccount> findByEmailIgnoringCase(@Param("email") String email);

    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO users (id, email, name, password_hash, created_at)
            VALUES (:id, :email, :name, :passwordHash, :createdAt)
            ON CONFLICT ON CONSTRAINT users_email_lower_excl DO NOTHING
            """, nativeQuery = true)
    int insertIfEmailAvailable(
            @Param("id") UUID id,
            @Param("email") String email,
            @Param("name") String name,
            @Param("passwordHash") String passwordHash,
            @Param("createdAt") Instant createdAt
    );
}
