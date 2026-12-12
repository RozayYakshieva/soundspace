package com.soundspace.auth;

import com.soundspace.common.IClock;
import com.soundspace.common.IIdGenerator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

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

    boolean register(String email, String name, String password) {
        String passwordHash = passwordEncoder.encode(password);
        return accounts.insertIfEmailAvailable(ids.newId(), email, name, passwordHash, clock.now()) == 1;
    }
}
