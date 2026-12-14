package com.soundspace.search;

import com.soundspace.common.ICurrentUser;
import com.soundspace.library.AudioFormat;
import com.soundspace.library.Track;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SearchControllerTest {

    private static final UUID USER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID TRACK_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final Track TRACK = new Track(TRACK_ID, USER, "Trance", "DJ", BigDecimal.ONE,
            "audio/" + TRACK_ID + ".mp3", 1000, AudioFormat.MP3, Instant.parse("2026-12-13T10:00:00Z"));

    private final SearchService search = mock(SearchService.class);
    private final ICurrentUser currentUser = mock(ICurrentUser.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        when(currentUser.userId()).thenReturn(USER);
        mvc = MockMvcBuilders.standaloneSetup(new SearchController(search, currentUser)).build();
    }

    @Test
    void returnsMatchingTracksInTrackCardFormat() throws Exception {
        when(search.search(USER, "tra")).thenReturn(List.of(TRACK));

        mvc.perform(get("/api/v1/search").param("q", "tra"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(TRACK_ID.toString()))
                .andExpect(jsonPath("$[0].title").value("Trance"))
                .andExpect(jsonPath("$[0].author").value("DJ"))
                .andExpect(jsonPath("$[0].duration_seconds").value(1));
    }

    @Test
    void nothingFoundIsAnEmptyListWith200() throws Exception {
        when(search.search(USER, "zzz")).thenReturn(List.of());

        mvc.perform(get("/api/v1/search").param("q", "zzz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void missingQueryParameterIsPassedAsNull() throws Exception {
        mvc.perform(get("/api/v1/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(search).search(USER, null);
    }
}
