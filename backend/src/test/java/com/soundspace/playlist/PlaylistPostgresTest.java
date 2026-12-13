package com.soundspace.playlist;

import com.soundspace.SoundSpaceApplication;
import com.soundspace.common.IClock;
import com.soundspace.common.IIdGenerator;
import jakarta.servlet.Filter;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = SoundSpaceApplication.class,
        properties = "soundspace.auth.allowed-origin=http://127.0.0.1:5173")
@Import(PlaylistTestDatabase.class)
@EnabledIfSystemProperty(named = "soundspace.integration", matches = "true")
class PlaylistPostgresTest {
    private static final String PATH = "/api/v1/playlists";
    private static final String ORIGIN = "http://127.0.0.1:5173";
    private static final String PASSWORD = "playlist-test-1";
    private static final String COOKIE_NAME = "SOUNDSPACE_SESSION";
    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00.123456Z");
    private static final String AUTH_REQUIRED = """
            {"errors":{"auth":"Требуется вход в систему"}}
            """;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter security;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private JsonMapper json;

    @MockitoBean
    private IClock clock;

    @MockitoBean
    private IIdGenerator ids;

    private final List<UUID> registeredUsers = new ArrayList<>();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        when(clock.now()).thenReturn(NOW);
        when(ids.newId()).thenAnswer(call -> UUID.randomUUID());
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .addFilters(security)
                .build();
    }

    @AfterEach
    void deleteTestUsers() {
        for (UUID owner : registeredUsers) {
            jdbc.sql("DELETE FROM playlists WHERE owner_id = :owner").param("owner", owner).update();
            jdbc.sql("DELETE FROM tracks WHERE owner_id = :owner").param("owner", owner).update();
            jdbc.sql("DELETE FROM users WHERE id = :owner").param("owner", owner).update();
        }
    }

    @Test
    void persistsPlaylistsAndListsOnlyTheCurrentUsersPlaylistsInOrder() throws Exception {
        TestUser alice = registerAndLogin();
        TestUser bob = registerAndLogin();
        mvc.perform(get(PATH).cookie(alice.cookie()))
                .andExpect(status().isOk()).andExpect(content().json("[]"));

        String firstName = "🎵";
        UUID firstId = create(alice, """
                {"name":"%s","owner_id":"%s"}
                """.formatted(firstName, bob.id()), firstName, NOW);
        create(bob, "{\"name\":\"Чужой плейлист\"}", "Чужой плейлист", NOW);

        Instant later = NOW.plusSeconds(1);
        when(clock.now()).thenReturn(later);
        String newestName = "🎵".repeat(100);
        UUID latestId = create(alice, "{\"name\":\"" + newestName + "\"}", newestName, later);

        assertThat(storedPlaylist(firstId)).isEqualTo(new StoredPlaylist(alice.id(), firstName, null, NOW));

        mvc.perform(get(PATH).cookie(alice.cookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(latestId.toString()))
                .andExpect(jsonPath("$[0].name").value(newestName))
                .andExpect(jsonPath("$[0].cover_available").value(false))
                .andExpect(jsonPath("$[0].created_at").value(later.toString()))
                .andExpect(jsonPath("$[1].id").value(firstId.toString()));
        mvc.perform(get(PATH).cookie(bob.cookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Чужой плейлист"));
    }

    @Test
    void invalidNamesDoNotCreateDatabaseRows() throws Exception {
        TestUser user = registerAndLogin();

        for (String invalid : List.of("", "null", "{}", "{\"owner_id\":\"ignored\"}", "{\"name\":null}", "{\"name\":\"\"}", "{\"name\":\"  \"}",
                "{\"name\":\"\\u00a0\"}", "{\"name\":\"" + "x".repeat(101) + "\"}")) {
            mvc.perform(jsonPost(PATH, invalid).cookie(user.cookie())).andExpect(status().is(422));
        }

        assertNoPlaylists(user);
    }

    @Test
    void wrongNameTypesAndMalformedJsonDoNotCreateDatabaseRows() throws Exception {
        TestUser user = registerAndLogin();

        for (String invalid : List.of("{\"name\":123}", "{\"name\":true}", "{\"name\":[]}",
                "{\"name\":{}}", "{\"name\":")) {
            mvc.perform(jsonPost(PATH, invalid).cookie(user.cookie())).andExpect(status().isBadRequest());
        }

        assertNoPlaylists(user);
    }

    @Test
    void repeatedUuidCannotOverwriteAnotherOwnersPlaylist() throws Exception {
        TestUser owner = registerAndLogin();
        TestUser otherUser = registerAndLogin();
        UUID id = create(owner, "{\"name\":\"Original\"}", "Original", NOW);
        when(ids.newId()).thenReturn(id);
        when(clock.now()).thenReturn(NOW.plusSeconds(1));

        assertThatThrownBy(() -> mvc.perform(jsonPost(PATH, "{\"name\":\"Replacement\"}").cookie(otherUser.cookie())))
                .isInstanceOf(ServletException.class)
                .hasCauseInstanceOf(DataIntegrityViolationException.class);

        assertThat(storedPlaylist(id)).isEqualTo(new StoredPlaylist(owner.id(), "Original", null, NOW));
        mvc.perform(get(PATH).cookie(owner.cookie())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()));
        assertNoPlaylists(otherUser);
    }

    @Test
    void rejectsBothEndpointsWithoutAnActiveSession() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(post(PATH)).andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(get(PATH).cookie(new Cookie(COOKIE_NAME, "unknown")))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(jsonPost(PATH, "{\"name\":\"Unauthorized\"}").cookie(new Cookie(COOKIE_NAME, "unknown")))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
    }

    @Test
    void returnsAnEmptyArrayForAnOwnedPlaylistWithoutTracks() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Empty\"}", "Empty", NOW);

        mvc.perform(get(PATH + "/{id}/tracks", playlistId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void returnsTrackCardsByPositionAndReflectsMembershipChanges() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Ordered\"}", "Ordered", NOW);
        UUID otherPlaylistId = create(owner, "{\"name\":\"Other\"}", "Other", NOW);
        UUID firstTrack = insertTrack(owner, "First");
        UUID lastTrack = insertTrack(owner, "Last");
        UUID middleTrack = insertTrack(owner, "Middle");
        insertMembership(playlistId, lastTrack, 50);
        insertMembership(playlistId, firstTrack, 10);
        insertMembership(otherPlaylistId, middleTrack, 10);

        var request = get(PATH + "/{id}/tracks", playlistId).cookie(owner.cookie());
        mvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(firstTrack.toString(), lastTrack.toString())))
                .andExpect(jsonPath("$[0].title").value("First"))
                .andExpect(jsonPath("$[0].author").value("Artist"))
                .andExpect(jsonPath("$[0].genre").value("Rock"))
                .andExpect(jsonPath("$[0].album_title").value("Album"))
                .andExpect(jsonPath("$[0].duration_seconds").value(12.5))
                .andExpect(jsonPath("$[0].play_count").value(2))
                .andExpect(jsonPath("$[0].cover_available").value(true))
                .andExpect(jsonPath("$[0].created_at").value(NOW.toString()));

        insertMembership(playlistId, middleTrack, 30);
        mvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(
                        firstTrack.toString(), middleTrack.toString(), lastTrack.toString())));

        jdbc.sql("DELETE FROM playlist_tracks WHERE playlist_id = :playlist AND track_id = :track")
                .param("playlist", playlistId).param("track", middleTrack).update();
        mvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(firstTrack.toString(), lastTrack.toString())));
    }

    @Test
    void distinguishesAnotherUsersPlaylistFromAMissingPlaylist() throws Exception {
        TestUser owner = registerAndLogin();
        TestUser otherUser = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Private\"}", "Private", NOW);
        insertMembership(playlistId, insertTrack(owner, "Private track"), 1);

        mvc.perform(get(PATH + "/{id}/tracks", playlistId).cookie(otherUser.cookie()))
                .andExpect(status().isForbidden())
                .andExpect(content().json("""
                        {"errors":{"playlist":"Нет доступа к плейлисту"}}
                        """));
        mvc.perform(get(PATH + "/{id}/tracks", UUID.randomUUID()).cookie(otherUser.cookie()))
                .andExpect(status().isNotFound())
                .andExpect(content().json("""
                        {"errors":{"playlist":"Плейлист не найден"}}
                        """));
    }

    @Test
    void requiresAnActiveSessionToReadPlaylistTracks() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Private\"}", "Private", NOW);
        String url = PATH + "/" + playlistId + "/tracks";

        mvc.perform(get(url))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(get(url).cookie(new Cookie(COOKIE_NAME, "unknown")))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));

        when(clock.now()).thenReturn(NOW.plusSeconds(8 * 24 * 60 * 60));
        mvc.perform(get(url).cookie(owner.cookie()))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
    }

    private UUID insertTrack(TestUser owner, String title) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO tracks (id, owner_id, title, author, genre, album_title, duration_seconds, audio_key,
                                    cover_key, file_size, format, play_count, created_at)
                VALUES (:id, :owner, :title, 'Artist', 'Rock', 'Album', 12.5, :audio,
                        :cover, 100, 'MP3', 2, :createdAt)
                """)
                .param("id", id).param("owner", owner.id()).param("title", title)
                .param("audio", "audio/" + id + ".mp3").param("cover", "covers/" + id + ".png")
                .param("createdAt", OffsetDateTime.parse(NOW.toString())).update();
        return id;
    }

    private void insertMembership(UUID playlistId, UUID trackId, int position) {
        jdbc.sql("INSERT INTO playlist_tracks (playlist_id, track_id, position) VALUES (:playlist, :track, :position)")
                .param("playlist", playlistId).param("track", trackId).param("position", position).update();
    }

    private TestUser registerAndLogin() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String registered = mvc.perform(jsonPost("/api/v1/auth/register", """
                        {"email":"%s","name":"Playlist Tester","password":"%s"}
                        """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(json.readTree(registered).get("id").asString());
        registeredUsers.add(id);

        Cookie cookie = mvc.perform(jsonPost("/api/v1/auth/login", """
                        {"email":"%s","password":"%s"}
                        """.formatted(email, PASSWORD)))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie(COOKIE_NAME);
        assertThat(cookie).isNotNull();
        return new TestUser(id, cookie);
    }

    private UUID create(TestUser user, String body, String expectedName, Instant expectedTime) throws Exception {
        String response = mvc.perform(jsonPost(PATH, body).cookie(user.cookie()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(expectedName))
                .andExpect(jsonPath("$.cover_available").value(false))
                .andExpect(jsonPath("$.created_at").value(expectedTime.toString()))
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(response).get("id").asString());
    }

    private void assertNoPlaylists(TestUser user) throws Exception {
        assertThat(jdbc.sql("SELECT count(*) FROM playlists WHERE owner_id = :owner")
                .param("owner", user.id()).query(Long.class).single()).isZero();
        mvc.perform(get(PATH).cookie(user.cookie()))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    private StoredPlaylist storedPlaylist(UUID id) {
        return jdbc.sql("SELECT owner_id, name, cover_key, created_at FROM playlists WHERE id = :id")
                .param("id", id)
                .query((row, rowNum) -> new StoredPlaylist(
                        row.getObject("owner_id", UUID.class), row.getString("name"), row.getString("cover_key"),
                        row.getObject("created_at", OffsetDateTime.class).toInstant()))
                .single();
    }

    private MockHttpServletRequestBuilder jsonPost(String path, String body) {
        return post(path).header(HttpHeaders.ORIGIN, ORIGIN).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private record TestUser(UUID id, Cookie cookie) {
    }

    private record StoredPlaylist(UUID owner, String name, String coverKey, Instant createdAt) {
    }
}
