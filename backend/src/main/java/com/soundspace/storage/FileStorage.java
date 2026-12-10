package com.soundspace.storage;

import org.springframework.core.io.Resource;

import java.io.InputStream;
import java.util.Optional;

public interface FileStorage {
    String save(String key, InputStream content);

    Optional<Resource> read(String key);

    void delete(String key);

    boolean exists(String key);
}
