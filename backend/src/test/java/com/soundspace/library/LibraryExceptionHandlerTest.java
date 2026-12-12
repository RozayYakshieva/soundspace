package com.soundspace.library;

import com.soundspace.common.ApiErrors;
import com.soundspace.storage.StorageException;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class LibraryExceptionHandlerTest {

    private final LibraryExceptionHandler handler = new LibraryExceptionHandler();

    @Test
    void springUploadLimitMapsTo413() {
        ResponseEntity<ApiErrors> response = handler.tooLarge(new MaxUploadSizeExceededException(52_428_800L));

        assertEquals(413, response.getStatusCode().value());
        assertEquals("Размер файла превышает 50 МБ", response.getBody().errors().get("audio"));
    }

    @Test
    void storageFailureMapsTo500WithoutLeakingDetails() {
        ResponseEntity<ApiErrors> response = handler.storage(
                new StorageException("Saving error: file audio/secret.mp3", new RuntimeException()));

        assertEquals(500, response.getStatusCode().value());
        assertFalse(response.getBody().errors().get("server").contains("secret"));
    }
}
