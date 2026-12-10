package com.soundspace.common;

import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class SystemClock implements IClock {
    @Override
    public Instant now() {
        return Instant.now();
    }
}
