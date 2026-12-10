package com.soundspace.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LocalFileStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void savedFileCanBeRead() throws IOException {
        LocalFileStorage storage = new LocalFileStorage(tempDir);

        storage.save("audio/a.mp3", new ByteArrayInputStream(new byte[]{1, 2, 3}));

        assertTrue(storage.exists("audio/a.mp3"));
        Optional<Resource> resource = storage.read("audio/a.mp3");
        assertTrue(resource.isPresent());
        assertEquals(3, resource.get().contentLength());
    }

    @Test
    void readingMissingFileReturnsEmpty() {
        LocalFileStorage storage = new LocalFileStorage(tempDir);

        assertTrue(storage.read("audio/none.mp3").isEmpty());
    }

    @Test
    void deleteRemovesFileAndIsSafeToRepeat() {
        LocalFileStorage storage = new LocalFileStorage(tempDir);
        storage.save("audio/a.mp3", new ByteArrayInputStream(new byte[]{1}));

        storage.delete("audio/a.mp3");
        storage.delete("audio/a.mp3");

        assertFalse(storage.exists("audio/a.mp3"));
    }

    @Test
    void keyOutsideRootIsRejected() {
        LocalFileStorage storage = new LocalFileStorage(tempDir);

        assertThrows(IllegalArgumentException.class,
                () -> storage.save("../evil.mp3", new ByteArrayInputStream(new byte[]{1})));
    }
}
