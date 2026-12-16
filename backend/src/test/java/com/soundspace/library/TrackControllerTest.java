package com.soundspace.library;

import com.soundspace.common.CommonExceptionHandler;
import com.soundspace.common.ICurrentUser;
import com.soundspace.common.ImageFormat;
import com.soundspace.common.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TrackControllerTest {

    private static final UUID USER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID TRACK_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final Track TRACK = new Track(TRACK_ID, USER, "Song", "Artist",
            new BigDecimal("215.5"), "audio/" + TRACK_ID + ".mp3", 3, AudioFormat.MP3,
            Instant.parse("2026-12-12T10:00:00Z"));
    private static final byte[] BYTES = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9};

    private final LibraryService library = mock(LibraryService.class);
    private final ICurrentUser currentUser = mock(ICurrentUser.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        when(currentUser.userId()).thenReturn(USER);
        mvc = MockMvcBuilders.standaloneSetup(new TrackController(library, currentUser))
                .setControllerAdvice(new LibraryExceptionHandler(), new CommonExceptionHandler())
                .build();
    }

    private static MockMultipartFile audio() {
        return new MockMultipartFile("audio", "a.mp3", "audio/mpeg", new byte[]{1, 2, 3});
    }

    private static MockMultipartFile image() {
        return new MockMultipartFile("image", "c.png", "image/png", new byte[]{1, 2, 3});
    }

    private void givenAudio() {
        when(library.openAudio(USER, TRACK_ID))
                .thenReturn(new TrackAudio(new ByteArrayResource(BYTES), AudioFormat.MP3));
    }

    @Test
    void uploadReturns201WithTrackCard() throws Exception {
        when(library.upload(eq(USER), eq("Song"), eq("Artist"), eq("a.mp3"), eq(3L), any()))
                .thenReturn(TRACK);

        mvc.perform(multipart("/api/v1/tracks").file(audio())
                        .param("title", "Song").param("author", "Artist"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(TRACK_ID.toString()))
                .andExpect(jsonPath("$.title").value("Song"))
                .andExpect(jsonPath("$.author").value("Artist"))
                .andExpect(jsonPath("$.duration_seconds").value(215.5))
                .andExpect(jsonPath("$.play_count").value(0))
                .andExpect(jsonPath("$.cover_available").value(false));
    }

    @ParameterizedTest
    @CsvSource({"INVALID_FIELD,422", "UNSUPPORTED_FORMAT,415", "FILE_TOO_LARGE,413"})
    void validationErrorsMapToHttpStatus(ValidationException.Kind kind, int expectedStatus) throws Exception {
        when(library.upload(any(), any(), any(), any(), anyLong(), any()))
                .thenThrow(new ValidationException(kind, "title", "Текст ошибки"));

        mvc.perform(multipart("/api/v1/tracks").file(audio())
                        .param("title", "Song").param("author", "Artist"))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.errors.title").value("Текст ошибки"));
    }

    @Test
    void missingAudioPartIsPassedAsNoFile() throws Exception {
        when(library.upload(any(), any(), any(), any(), anyLong(), any())).thenReturn(TRACK);

        mvc.perform(multipart("/api/v1/tracks").param("title", "Song").param("author", "Artist"))
                .andExpect(status().isCreated());

        verify(library).upload(eq(USER), eq("Song"), eq("Artist"), isNull(), eq(0L), any());
    }

    @Test
    void listReturnsOwnTracks() throws Exception {
        when(library.list(USER)).thenReturn(List.of(TRACK));

        mvc.perform(get("/api/v1/tracks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Song"));
    }

    @Test
    void patchReturnsUpdatedCard() throws Exception {
        Track updated = new Track(TRACK_ID, USER, "Song", "Artist", BigDecimal.ONE,
                "audio/" + TRACK_ID + ".mp3", 3, AudioFormat.MP3, Instant.parse("2026-12-12T10:00:00Z"));
        updated.changeGenre("Rock");
        updated.changeAlbumTitle("Album");
        when(library.updateMetadata(USER, TRACK_ID, "Rock", "Album")).thenReturn(updated);

        mvc.perform(patch("/api/v1/tracks/{id}", TRACK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"genre\":\"Rock\",\"album_title\":\"Album\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.genre").value("Rock"))
                .andExpect(jsonPath("$.album_title").value("Album"));
    }

    @Test
    void patchWithOnlyGenrePassesNullForTheOtherField() throws Exception {
        when(library.updateMetadata(USER, TRACK_ID, "Rock", null)).thenReturn(TRACK);

        mvc.perform(patch("/api/v1/tracks/{id}", TRACK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"genre\":\"Rock\"}"))
                .andExpect(status().isOk());

        verify(library).updateMetadata(USER, TRACK_ID, "Rock", null);
    }

    @Test
    void patchWithEmptyObjectPassesNullForBothFields() throws Exception {
        when(library.updateMetadata(USER, TRACK_ID, null, null)).thenReturn(TRACK);

        mvc.perform(patch("/api/v1/tracks/{id}", TRACK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        verify(library).updateMetadata(USER, TRACK_ID, null, null);
    }

    @Test
    void patchWithTooLongValueIs422() throws Exception {
        when(library.updateMetadata(eq(USER), eq(TRACK_ID), any(), any()))
                .thenThrow(new ValidationException(ValidationException.Kind.INVALID_FIELD,
                        "genre", "Genre must be 50 characters or fewer."));

        mvc.perform(patch("/api/v1/tracks/{id}", TRACK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"genre\":\"x\"}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors.genre").value("Genre must be 50 characters or fewer."));
    }

    @Test
    void patchOfForeignTrackIs403() throws Exception {
        when(library.updateMetadata(eq(USER), eq(TRACK_ID), any(), any()))
                .thenThrow(new TrackAccessDeniedException());

        mvc.perform(patch("/api/v1/tracks/{id}", TRACK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"genre\":\"Rock\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.track").value("You do not have access to this track."));
    }

    @Test
    void patchOfMissingTrackIs404() throws Exception {
        when(library.updateMetadata(eq(USER), eq(TRACK_ID), any(), any()))
                .thenThrow(new TrackNotFoundException());

        mvc.perform(patch("/api/v1/tracks/{id}", TRACK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"genre\":\"Rock\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors.track").value("Track not found."));
    }

    @Test
    void setCoverReturnsCardWithCoverAvailable() throws Exception {
        Track withCover = new Track(TRACK_ID, USER, "Song", "Artist", BigDecimal.ONE,
                "audio/" + TRACK_ID + ".mp3", 3, AudioFormat.MP3, Instant.parse("2026-12-12T10:00:00Z"));
        withCover.changeCoverKey("covers/c.png");
        when(library.setCover(eq(USER), eq(TRACK_ID), eq("c.png"), eq(3L), any())).thenReturn(withCover);

        mvc.perform(multipart(HttpMethod.PUT, "/api/v1/tracks/{id}/cover", TRACK_ID).file(image()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(TRACK_ID.toString()))
                .andExpect(jsonPath("$.cover_available").value(true));
    }

    @ParameterizedTest
    @CsvSource({"INVALID_FIELD,422", "UNSUPPORTED_FORMAT,415", "FILE_TOO_LARGE,413"})
    void coverValidationErrorsMapToHttpStatus(ValidationException.Kind kind, int expectedStatus) throws Exception {
        when(library.setCover(any(), any(), any(), anyLong(), any()))
                .thenThrow(new ValidationException(kind, "image", "Текст ошибки"));

        mvc.perform(multipart(HttpMethod.PUT, "/api/v1/tracks/{id}/cover", TRACK_ID).file(image()))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.errors.image").value("Текст ошибки"));
    }

    @Test
    void missingImagePartIsPassedAsNoFile() throws Exception {
        when(library.setCover(any(), any(), any(), anyLong(), any())).thenReturn(TRACK);

        mvc.perform(multipart(HttpMethod.PUT, "/api/v1/tracks/{id}/cover", TRACK_ID))
                .andExpect(status().isOk());

        verify(library).setCover(eq(USER), eq(TRACK_ID), isNull(), eq(0L), any());
    }

    @Test
    void setCoverOfForeignTrackIs403() throws Exception {
        when(library.setCover(any(), any(), any(), anyLong(), any()))
                .thenThrow(new TrackAccessDeniedException());

        mvc.perform(multipart(HttpMethod.PUT, "/api/v1/tracks/{id}/cover", TRACK_ID).file(image()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.track").value("You do not have access to this track."));
    }

    @Test
    void getCoverReturnsImageWithContentType() throws Exception {
        when(library.openCover(USER, TRACK_ID))
                .thenReturn(new TrackCover(new ByteArrayResource(BYTES), ImageFormat.PNG));

        mvc.perform(get("/api/v1/tracks/{id}/cover", TRACK_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(BYTES));
    }

    @Test
    void getCoverWithoutCoverIs404() throws Exception {
        when(library.openCover(USER, TRACK_ID))
                .thenThrow(new NotFoundException("cover", "Cover image not found."));

        mvc.perform(get("/api/v1/tracks/{id}/cover", TRACK_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors.cover").value("Cover image not found."));
    }

    @Test
    void getCoverOfForeignTrackIs403() throws Exception {
        when(library.openCover(USER, TRACK_ID)).thenThrow(new TrackAccessDeniedException());

        mvc.perform(get("/api/v1/tracks/{id}/cover", TRACK_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.track").value("You do not have access to this track."));
    }

    @Test
    void streamReturnsWholeFileWithAudioContentType() throws Exception {
        givenAudio();

        mvc.perform(get("/api/v1/tracks/{id}/stream", TRACK_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentType("audio/mpeg"))
                .andExpect(header().string("Accept-Ranges", "bytes"))
                .andExpect(content().bytes(BYTES));
    }

    @Test
    void streamSupportsRangeRequests() throws Exception {
        givenAudio();

        mvc.perform(get("/api/v1/tracks/{id}/stream", TRACK_ID).header("Range", "bytes=2-5"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes 2-5/10"))
                .andExpect(content().bytes(new byte[]{2, 3, 4, 5}));
    }

    @Test
    void rangeOutsideTheFileIs416() throws Exception {
        givenAudio();

        mvc.perform(get("/api/v1/tracks/{id}/stream", TRACK_ID)
                        .header("Range", "bytes=100-200"))
                .andExpect(status().isRequestedRangeNotSatisfiable())
                .andExpect(header().string("Content-Range", "bytes */10"))
                .andExpect(content().bytes(new byte[0]));
    }

    @Test
    void streamOfForeignTrackIs403() throws Exception {
        when(library.openAudio(USER, TRACK_ID)).thenThrow(new TrackAccessDeniedException());

        mvc.perform(get("/api/v1/tracks/{id}/stream", TRACK_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.track").value("You do not have access to this track."));
    }

    @Test
    void streamOfMissingTrackIs404() throws Exception {
        when(library.openAudio(USER, TRACK_ID)).thenThrow(new TrackNotFoundException());

        mvc.perform(get("/api/v1/tracks/{id}/stream", TRACK_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors.track").value("Track not found."));
    }

    @Test
    void deleteReturns204() throws Exception {
        mvc.perform(delete("/api/v1/tracks/{id}", TRACK_ID))
                .andExpect(status().isNoContent());

        verify(library).delete(USER, TRACK_ID);
    }

    @Test
    void deleteOfForeignTrackIs403() throws Exception {
        doThrow(new TrackAccessDeniedException()).when(library).delete(USER, TRACK_ID);

        mvc.perform(delete("/api/v1/tracks/{id}", TRACK_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.track").value("You do not have access to this track."));
    }

    @Test
    void deleteOfMissingTrackIs404() throws Exception {
        doThrow(new TrackNotFoundException()).when(library).delete(USER, TRACK_ID);

        mvc.perform(delete("/api/v1/tracks/{id}", TRACK_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors.track").value("Track not found."));
    }
}
