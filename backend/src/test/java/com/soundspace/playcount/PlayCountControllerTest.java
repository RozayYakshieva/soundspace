package com.soundspace.playcount;

import com.soundspace.common.CommonExceptionHandler;
import com.soundspace.common.ICurrentUser;
import com.soundspace.library.LibraryExceptionHandler;
import com.soundspace.library.TrackAccessDeniedException;
import com.soundspace.library.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PlayCountControllerTest {

    private static final UUID USER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID TRACK_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID PLAYBACK_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final String URL = "/api/v1/tracks/{id}/plays";

    private final PlayCountService service = mock(PlayCountService.class);
    private final ICurrentUser currentUser = mock(ICurrentUser.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        when(currentUser.userId()).thenReturn(USER);
        mvc = MockMvcBuilders.standaloneSetup(new PlayCountController(service, currentUser))
                .setControllerAdvice(new LibraryExceptionHandler(), new CommonExceptionHandler())
                .build();
    }

    @Test
    void endedEventReturnsCurrentCounter() throws Exception {
        when(service.countOnce(USER, TRACK_ID, PLAYBACK_ID, "ended", null)).thenReturn(7);

        mvc.perform(post(URL, TRACK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playback_id\":\"" + PLAYBACK_ID + "\",\"event\":\"ended\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.play_count").value(7));

        verify(service).countOnce(eq(USER), eq(TRACK_ID), eq(PLAYBACK_ID), eq("ended"), isNull());
    }

    @Test
    void seekEventPassesPositionToService() throws Exception {
        when(service.countOnce(any(), any(), any(), any(), any())).thenReturn(2);

        mvc.perform(post(URL, TRACK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playback_id\":\"" + PLAYBACK_ID
                                + "\",\"event\":\"seek\",\"position_seconds\":120.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.play_count").value(2));

        verify(service).countOnce(USER, TRACK_ID, PLAYBACK_ID, "seek", new BigDecimal("120.5"));
    }

    @Test
    void validationErrorIs422WithFieldName() throws Exception {
        when(service.countOnce(any(), any(), any(), any(), any()))
                .thenThrow(new ValidationException(ValidationException.Kind.INVALID_FIELD,
                        "event", "Unrecognized playback event."));

        mvc.perform(post(URL, TRACK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playback_id\":\"" + PLAYBACK_ID + "\",\"event\":\"pause\"}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors.event").value("Unrecognized playback event."));
    }

    @Test
    void foreignTrackIs403() throws Exception {
        when(service.countOnce(any(), any(), any(), any(), any())).thenThrow(new TrackAccessDeniedException());

        mvc.perform(post(URL, TRACK_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playback_id\":\"" + PLAYBACK_ID + "\",\"event\":\"ended\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.track").value("You do not have access to this track."));
    }
}
