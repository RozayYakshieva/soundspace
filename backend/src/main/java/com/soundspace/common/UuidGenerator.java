package com.soundspace.common;

import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class UuidGenerator implements IIdGenerator {
    @Override
    public UUID newId() {
        return UUID.randomUUID();
    }
}
