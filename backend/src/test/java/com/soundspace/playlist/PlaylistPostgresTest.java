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
