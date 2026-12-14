package com.soundspace.library;

import com.soundspace.common.ApiErrors;
import com.soundspace.common.InvalidImageException;
import com.soundspace.storage.StorageException;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class LibraryExceptionHandlerTest {

    private final LibraryExceptionHandler handler = new LibraryExceptionHandler();

    @Test
    void springUploadLimitForAudioMapsTo413() {
        ResponseEntity<ApiErrors> response = handler.tooLarge(
                new MaxUploadSizeExceededException(52_428_800L),
                new MockHttpServletRequest("POST", "/api/v1/tracks"));

        assertEquals(413, response.getStatusCode().value());
        assertEquals("Размер файла превышает 50 МБ", response.getBody().errors().get("audio"));
    }

    @Test
    void springUploadLimitForTrackCoverMapsTo413WithImageMessage() {
        ResponseEntity<ApiErrors> response = handler.tooLarge(
                new MaxUploadSizeExceededException(52_428_800L),
                new MockHttpServletRequest("PUT", "/api/v1/tracks/22222222-2222-2222-2222-222222222222/cover"));

        assertEquals(413, response.getStatusCode().value());
        assertEquals("Размер изображения превышает 10 МБ", response.getBody().errors().get("image"));
        assertNull(response.getBody().errors().get("audio"));
    }

    @Test
    void springUploadLimitForPlaylistCoverMapsTo413WithImageMessage() {
        ResponseEntity<ApiErrors> response = handler.tooLarge(
                new MaxUploadSizeExceededException(52_428_800L),
                new MockHttpServletRequest("PUT", "/api/v1/playlists/22222222-2222-2222-2222-222222222222/cover"));

        assertEquals(413, response.getStatusCode().value());
        assertEquals(InvalidImageException.INVALID_FORMAT_OR_SIZE, response.getBody().errors().get("image"));
        assertNull(response.getBody().errors().get("audio"));
    }

    @Test
    void storageFailureMapsTo500WithoutLeakingDetails() {
        ResponseEntity<ApiErrors> response = handler.storage(
                new StorageException("Saving error: file audio/secret.mp3", new RuntimeException()));

        assertEquals(500, response.getStatusCode().value());
        assertFalse(response.getBody().errors().get("server").contains("secret"));
    }
}
