package com.soundspace.playlist;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PlaylistControllerTest {
    private static final String PATH = "/api/v1/playlists";
    private static final UUID ID = UUID.fromString("5b249eff-6013-4f82-a597-34a0dddc6d09");
    private static final UUID OWNER = UUID.fromString("2b089944-58af-4e31-bacb-d874259c6df1");
    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");
    private static final String NAME_REQUIRED = "Укажите название плейлиста";
    private static final String NAME_TOO_LONG = "Название не должно превышать 100 символов";

    private final PlaylistService playlists = mock(PlaylistService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new PlaylistController(playlists))
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 100})
    void createsPlaylistWithANameWithinTheCodePointLimit(int length) throws Exception {
        String name = "🎵".repeat(length);
        when(playlists.create(name)).thenReturn(new Playlist(ID, OWNER, name, NOW));

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.cover_available").value(false))
                .andExpect(jsonPath("$.created_at").value(NOW.toString()));
    }

    @ParameterizedTest
    @MethodSource("invalidNames")
    void rejectsInvalidNamesBeforeCallingTheService(String body, String message) throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors.name").value(message));

        verifyNoInteractions(playlists);
    }

    private static Stream<Arguments> invalidNames() {
        return Stream.of(
                Arguments.of("", NAME_REQUIRED),
                Arguments.of("null", NAME_REQUIRED),
                Arguments.of("{}", NAME_REQUIRED),
                Arguments.of("{\"owner_id\":\"ignored\"}", NAME_REQUIRED),
                Arguments.of("{\"name\":null}", NAME_REQUIRED),
                Arguments.of("{\"name\":\"\"}", NAME_REQUIRED),
                Arguments.of("{\"name\":\"   \"}", NAME_REQUIRED),
                Arguments.of("{\"name\":\"\\u00a0\\u202f\\u2007\"}", NAME_REQUIRED),
                Arguments.of("{\"name\":\"\\t\\n\\u0085\"}", NAME_REQUIRED),
                Arguments.of("{\"name\":\"" + " ".repeat(101) + "\"}", NAME_REQUIRED),
                Arguments.of("{\"name\":\"" + "🎵".repeat(101) + "\"}", NAME_TOO_LONG),
                Arguments.of("{\"name\":\"name\\u0000\"}", "Укажите корректное название плейлиста")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"name\":123}", "{\"name\":true}", "{\"name\":[]}", "{\"name\":{}}",
            "{\"name\":", "{\"name\":\"valid\"} {\"name\":\"extra\"}"})
    void rejectsWrongTypesAndMalformedJsonBeforeCallingTheService(String body) throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(playlists);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "{}", "{\"track_id\":null}"})
    void requiresTrackIdForPlaylistMembership(String body) throws Exception {
        mvc.perform(post(PATH + "/{id}/tracks", ID).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors.track_id").value("Укажите трек"));

        verifyNoInteractions(playlists);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"track_id\":\"\"}", "{\"track_id\":\"wrong\"}", "{\"track_id\":\"1-1-1-1-1\"}",
            "{\"track_id\":\"AAAAAAAAAAAAAAAAAAAAAA==\"}", "{\"track_id\":123}"})
    void requiresCanonicalTrackUuid(String body) throws Exception {
        mvc.perform(post(PATH + "/{id}/tracks", ID).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors.track_id").value("Укажите корректный идентификатор трека"));

        verifyNoInteractions(playlists);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"track_id\":[]}", "{\"track_id\":{}}", "{\"track_id\":"})
    void rejectsInvalidJsonBeforeAddingTrack(String body) throws Exception {
        mvc.perform(post(PATH + "/{id}/tracks", ID).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(playlists);
    }

    @Test
    void rejectsMalformedPlaylistIdBeforeCallingTheService() throws Exception {
        mvc.perform(get(PATH + "/not-a-uuid/tracks")).andExpect(status().isBadRequest());

        verifyNoInteractions(playlists);
    }

    @Test
    void deletesPlaylistAndReturnsNoContent() throws Exception {
        mvc.perform(delete(PATH + "/{id}", ID))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(playlists).delete(ID);
    }

    @Test
    void forwardsMultipartImageAndReturnsUpdatedPlaylist() throws Exception {
        byte[] content = {1, 2, 3};
        var playlist = new Playlist(ID, OWNER, "Плейлист", NOW);
        playlist.changeCoverKey("cover.png");
        when(playlists.setCover(eq(ID), eq("cover.png"), eq(3L), any())).thenReturn(playlist);

        mvc.perform(multipart(HttpMethod.PUT, PATH + "/{id}/cover", ID)
                        .file(new MockMultipartFile("image", "cover.png", "image/png", content)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.cover_available").value(true));
    }

    @Test
    void rejectsMalformedPlaylistDeletionIdBeforeCallingTheService() throws Exception {
        mvc.perform(delete(PATH + "/{id}", "not-a-uuid")).andExpect(status().isBadRequest());

        verifyNoInteractions(playlists);
    }

    @Test
    void removesTrackUsingBothPathIdsAndReturnsNoContent() throws Exception {
        UUID trackId = UUID.randomUUID();

        mvc.perform(delete(PATH + "/{id}/tracks/{track_id}", ID, trackId))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(playlists).removeTrack(ID, trackId);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rejectsMalformedRemovalPathIds(boolean invalidPlaylistId) throws Exception {
        String playlistId = invalidPlaylistId ? "not-a-uuid" : ID.toString();
        String trackId = invalidPlaylistId ? UUID.randomUUID().toString() : "not-a-uuid";

        mvc.perform(delete(PATH + "/{id}/tracks/{track_id}", playlistId, trackId))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(playlists);
    }

    @Test
    void listsAnEmptyArray() throws Exception {
        when(playlists.list()).thenReturn(List.of());

        mvc.perform(get(PATH)).andExpect(status().isOk()).andExpect(content().json("[]"));
    }
}
