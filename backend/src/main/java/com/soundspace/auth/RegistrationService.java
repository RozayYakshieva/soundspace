package com.soundspace.auth;

import com.soundspace.common.IClock;
import com.soundspace.common.IIdGenerator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
class RegistrationService {
    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final IIdGenerator ids;
    private final IClock clock;

    RegistrationService(UserAccountRepository accounts, PasswordEncoder passwordEncoder, IIdGenerator ids, IClock clock) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.ids = ids;
        this.clock = clock;
    }

    Optional<UUID> register(String email, String name, String password) {
        String passwordHash = passwordEncoder.encode(password);
        UUID userId = ids.newId();
        int inserted = accounts.insertIfEmailAvailable(userId, email, name, passwordHash, clock.now());
        return inserted == 1 ? Optional.of(userId) : Optional.empty();
    }
}
