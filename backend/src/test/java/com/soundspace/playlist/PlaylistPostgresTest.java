package com.soundspace.playlist;

import com.soundspace.SoundSpaceApplication;
import com.soundspace.common.IClock;
import com.soundspace.common.IIdGenerator;
import com.soundspace.common.ImageValidator;
import com.soundspace.common.InvalidImageException;
import com.soundspace.storage.FileStorage;
import com.soundspace.storage.StorageException;
import jakarta.servlet.Filter;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import javax.sql.DataSource;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
            {"errors":{"auth":"Sign-in required."}}
            """;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter security;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JsonMapper json;

    @Autowired
    private PlatformTransactionManager transactions;

    @Autowired
    private PlaylistRepository playlistRepository;

    @MockitoSpyBean
    private FileStorage storage;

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
            jdbc.sql("SELECT cover_key FROM playlists WHERE owner_id = :owner AND cover_key IS NOT NULL")
                    .param("owner", owner).query(String.class).list().forEach(storage::delete);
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
                        {"errors":{"playlist":"You do not have access to this playlist."}}
                        """));
        mvc.perform(get(PATH + "/{id}/tracks", UUID.randomUUID()).cookie(otherUser.cookie()))
                .andExpect(status().isNotFound())
                .andExpect(content().json("""
                        {"errors":{"playlist":"Playlist not found."}}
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

    @Test
    void addsOwnedTrackAfterExistingPositionsAndReturnsTheTrackCard() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Append\"}", "Append", NOW);
        UUID firstTrack = insertTrack(owner, "First");
        UUID secondTrack = insertTrack(owner, "Second");
        UUID newTrack = insertTrack(owner, "Added");
        insertMembership(playlistId, secondTrack, 3_000_000_000L);
        insertMembership(playlistId, firstTrack, 4);

        mvc.perform(addTrack(playlistId, newTrack).cookie(owner.cookie()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(newTrack.toString()))
                .andExpect(jsonPath("$.title").value("Added"))
                .andExpect(jsonPath("$.duration_seconds").value(12.5));

        assertThat(storedMembership(playlistId)).containsExactly(
                new Membership(firstTrack, 4), new Membership(secondTrack, 3_000_000_000L),
                new Membership(newTrack, 3_000_000_001L));
        mvc.perform(get(PATH + "/{id}/tracks", playlistId).cookie(owner.cookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(
                        firstTrack.toString(), secondTrack.toString(), newTrack.toString())));
    }

    @Test
    void rejectsUnauthorizedOrInvalidAdditionsWithoutCreatingMemberships() throws Exception {
        TestUser owner = registerAndLogin();
        TestUser otherUser = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Private\"}", "Private", NOW);
        UUID ownedTrack = insertTrack(owner, "Owned");
        UUID otherTrack = insertTrack(otherUser, "Other");

        mvc.perform(addTrack(playlistId, ownedTrack))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(addTrack(playlistId, ownedTrack).cookie(new Cookie(COOKIE_NAME, "unknown")))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(addTrack(playlistId, otherTrack).cookie(otherUser.cookie()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.playlist").value("You do not have access to this playlist."));
        mvc.perform(addTrack(playlistId, otherTrack).cookie(owner.cookie()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.track").value("You do not have access to this track."));
        mvc.perform(addTrack(UUID.randomUUID(), ownedTrack).cookie(owner.cookie()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors.playlist").value("Playlist not found."));
        mvc.perform(addTrack(playlistId, UUID.randomUUID()).cookie(owner.cookie()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors.track").value("Track not found."));
        mvc.perform(jsonPost(PATH + "/" + playlistId + "/tracks", "{}").cookie(owner.cookie()))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors.track_id").value("Select a track."));
        assertThat(storedMembership(playlistId)).isEmpty();
    }

    @Test
    void concurrentRequestsCannotAddTheSameTrackTwice() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Concurrent duplicate\"}", "Concurrent duplicate", NOW);
        UUID trackId = insertTrack(owner, "Track");

        var responses = writeConcurrently(owner, playlistId, addTrack(playlistId, trackId), addTrack(playlistId, trackId));

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(201, 409);
        var duplicate = responses.stream().filter(response -> response.getStatus() == 409).findFirst().orElseThrow();
        assertThat(json.readTree(duplicate.getContentAsString()).at("/errors/track_id").asString())
                .isEqualTo("Track already added.");
        assertThat(storedMembership(playlistId)).containsExactly(new Membership(trackId, 1));
    }

    @Test
    void concurrentRequestsCompeteForTheLastSlot() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Last slot\"}", "Last slot", NOW);
        seedMemberships(owner, playlistId, 99);
        UUID firstTrack = insertTrack(owner, "First candidate");
        UUID secondTrack = insertTrack(owner, "Second candidate");

        var responses = writeConcurrently(owner, playlistId,
                addTrack(playlistId, firstTrack), addTrack(playlistId, secondTrack));

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(201, 409);
        boolean firstWon = responses.getFirst().getStatus() == 201;
        UUID winner = firstWon ? firstTrack : secondTrack;
        UUID rejected = firstWon ? secondTrack : firstTrack;
        var limit = firstWon ? responses.getLast() : responses.getFirst();
        assertThat(json.readTree(limit.getContentAsString()).at("/errors/playlist").asString())
                .isEqualTo("A playlist cannot contain more than 100 tracks.");

        var membership = storedMembership(playlistId);
        assertThat(membership).hasSize(100);
        assertThat(membership.getLast()).isEqualTo(new Membership(winner, 100));
        assertThat(membership).extracting(Membership::trackId).doesNotContain(rejected);
        mvc.perform(addTrack(playlistId, winner).cookie(owner.cookie()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.track_id").value("Track already added."));
        assertThat(storedMembership(playlistId)).isEqualTo(membership);
    }

    @Test
    void returnsNotFoundWhenTrackDeletionCommitsDuringAddition() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Delete race\"}", "Delete race", NOW);
        UUID trackId = insertTrack(owner, "Deleted");

        try (var executor = Executors.newVirtualThreadPerTaskExecutor();
             var connection = dataSource.getConnection();
             var statement = connection.prepareStatement("DELETE FROM tracks WHERE id = ?")) {
            connection.setAutoCommit(false);
            statement.setObject(1, trackId);
            assertThat(statement.executeUpdate()).isEqualTo(1);
            var adding = executor.submit(() -> mvc.perform(addTrack(playlistId, trackId).cookie(owner.cookie()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.errors.track").value("Track not found.")));

            awaitBlockedRequests(1);
            connection.commit();
            adding.get(15, TimeUnit.SECONDS);
        }
        assertThat(storedMembership(playlistId)).isEmpty();
    }

    @Test
    void removesOnlyThisMembershipAndPreservesSavedPositions() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Remove\"}", "Remove", NOW);
        UUID otherPlaylistId = create(owner, "{\"name\":\"Other\"}", "Other", NOW);
        UUID firstTrack = insertTrack(owner, "First");
        UUID removedTrack = insertTrack(owner, "Remove");
        UUID lastTrack = insertTrack(owner, "Last");
        insertMembership(playlistId, firstTrack, 10);
        insertMembership(playlistId, removedTrack, 20);
        insertMembership(playlistId, lastTrack, 30);
        insertMembership(otherPlaylistId, removedTrack, 1);

        mvc.perform(removeTrack(playlistId, removedTrack).cookie(owner.cookie()))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get(PATH + "/{id}/tracks", playlistId).cookie(owner.cookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(firstTrack.toString(), lastTrack.toString())));
        mvc.perform(get("/api/v1/tracks").cookie(owner.cookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(removedTrack.toString())));
        assertThat(storedMembership(playlistId)).containsExactly(new Membership(firstTrack, 10), new Membership(lastTrack, 30));
        assertThat(storedMembership(otherPlaylistId)).containsExactly(new Membership(removedTrack, 1));

        mvc.perform(removeTrack(playlistId, removedTrack).cookie(owner.cookie()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors.track_id").value("Track not found in this playlist."));
    }

    @Test
    void rejectedRemovalsLeaveExistingMembershipUntouched() throws Exception {
        TestUser owner = registerAndLogin();
        TestUser otherUser = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Private\"}", "Private", NOW);
        UUID trackId = insertTrack(owner, "Track");
        insertMembership(playlistId, trackId, 10);

        mvc.perform(removeTrack(playlistId, trackId))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(removeTrack(playlistId, trackId).cookie(new Cookie(COOKIE_NAME, "unknown")))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(removeTrack(playlistId, trackId).cookie(otherUser.cookie()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.playlist").value("You do not have access to this playlist."));
        mvc.perform(removeTrack(UUID.randomUUID(), trackId).cookie(owner.cookie()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors.playlist").value("Playlist not found."));
        mvc.perform(removeTrack(playlistId, UUID.randomUUID()).cookie(owner.cookie()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors.track_id").value("Track not found in this playlist."));
        assertThat(storedMembership(playlistId)).containsExactly(new Membership(trackId, 10));
    }

    @Test
    void addingAndRemovingTheSameTrackAreSerialized() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Concurrent changes\"}", "Concurrent changes", NOW);
        UUID changedTrack = insertTrack(owner, "Changed");
        UUID remainingTrack = insertTrack(owner, "Remaining");
        insertMembership(playlistId, changedTrack, 10);
        insertMembership(playlistId, remainingTrack, 20);

        var responses = writeConcurrently(owner, playlistId,
                removeTrack(playlistId, changedTrack), addTrack(playlistId, changedTrack));

        assertThat(responses.getFirst().getStatus()).isEqualTo(204);
        int addStatus = responses.getLast().getStatus();
        assertThat(addStatus).isIn(201, 409);
        var remaining = new Membership(remainingTrack, 20);
        if (addStatus == 201) {
            assertThat(storedMembership(playlistId)).containsExactly(remaining, new Membership(changedTrack, 21));
        } else {
            assertThat(storedMembership(playlistId)).containsExactly(remaining);
        }
    }

    @Test
    void deletesPlaylistAndItsMembershipsWhileKeepingTheTrackAndAudio() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Delete\"}", "Delete", NOW);
        UUID otherPlaylistId = create(owner, "{\"name\":\"Keep\"}", "Keep", NOW);
        UUID trackId = insertTrack(owner, "Shared track");
        insertMembership(playlistId, trackId, 1);
        insertMembership(otherPlaylistId, trackId, 5);
        String audioKey = "audio/" + trackId + ".mp3";
        byte[] audio = {1, 2, 3};
        storage.save(audioKey, new ByteArrayInputStream(audio));

        try {
            mvc.perform(deletePlaylist(playlistId).cookie(owner.cookie()))
                    .andExpect(status().isNoContent()).andExpect(content().string(""));
            mvc.perform(get(PATH).cookie(owner.cookie()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", contains(otherPlaylistId.toString())));
            mvc.perform(get("/api/v1/tracks").cookie(owner.cookie()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", contains(trackId.toString())));
            mvc.perform(get("/api/v1/tracks/{id}/stream", trackId).cookie(owner.cookie()))
                    .andExpect(status().isOk())
                    .andExpect(content().bytes(audio));
            assertThat(storedMembership(playlistId)).isEmpty();
            assertThat(storedMembership(otherPlaylistId)).containsExactly(new Membership(trackId, 5));

            mvc.perform(deletePlaylist(playlistId).cookie(owner.cookie()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.errors.playlist").value("Playlist not found."));
        } finally {
            storage.delete(audioKey);
        }
    }

    @Test
    void rejectsUnauthorizedPlaylistDeletionWithoutChangingThePlaylistOrMemberships() throws Exception {
        TestUser owner = registerAndLogin();
        TestUser otherUser = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Private\"}", "Private", NOW);
        UUID trackId = insertTrack(owner, "Track");
        insertMembership(playlistId, trackId, 1);

        mvc.perform(deletePlaylist(playlistId))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(deletePlaylist(playlistId).cookie(new Cookie(COOKIE_NAME, "unknown")))
                .andExpect(status().isUnauthorized()).andExpect(content().json(AUTH_REQUIRED));
        mvc.perform(deletePlaylist(playlistId).cookie(otherUser.cookie()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.playlist").value("You do not have access to this playlist."));
        mvc.perform(deletePlaylist(UUID.randomUUID()).cookie(owner.cookie()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors.playlist").value("Playlist not found."));

        assertThat(storedPlaylist(playlistId)).isEqualTo(new StoredPlaylist(owner.id(), "Private", null, NOW));
        assertThat(storedMembership(playlistId)).containsExactly(new Membership(trackId, 1));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void serializesPlaylistDeletionWithTrackMembershipChanges(boolean addingTrack) throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Concurrent deletion\"}", "Concurrent deletion", NOW);
        UUID trackId = insertTrack(owner, "Track");
        if (!addingTrack) {
            insertMembership(playlistId, trackId, 1);
        }
        var membershipChange = addingTrack ? addTrack(playlistId, trackId) : removeTrack(playlistId, trackId);

        var responses = writeConcurrently(owner, playlistId, deletePlaylist(playlistId), membershipChange);

        assertThat(responses.getFirst().getStatus()).isEqualTo(204);
        var membershipResponse = responses.getLast();
        assertThat(membershipResponse.getStatus()).isIn(addingTrack ? 201 : 204, 404);
        if (membershipResponse.getStatus() == 404) {
            assertThat(json.readTree(membershipResponse.getContentAsString()).at("/errors/playlist").asString())
                    .isEqualTo("Playlist not found.");
        }
        assertNoPlaylists(owner);
        assertThat(storedMembership(playlistId)).isEmpty();
        mvc.perform(get("/api/v1/tracks").cookie(owner.cookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(trackId.toString())));
    }

    @Test
    void retrievesAndReplacesPlaylistCoverAndUpdatesAvailability() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Cover\"}", "Cover", NOW);
        byte[] png = imageBytes("png", 0x00ff00);
        byte[] jpg = imageBytes("jpg", 0xff0000);

        mvc.perform(get(PATH + "/{id}/cover", playlistId).cookie(owner.cookie()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errors.cover").value("Cover image not found."));
        assertThat(storedPlaylist(playlistId).coverKey()).isNull();

        String oldKey = storeCover(owner, playlistId, "first.png", png);
        mvc.perform(get(PATH + "/{id}/cover", playlistId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(png));

        String newKey = storeCover(owner, playlistId, "second.jpeg", jpg);

        assertThat(newKey).isNotEqualTo(oldKey);
        assertThat(storage.exists(oldKey)).isFalse();
        mvc.perform(get(PATH + "/{id}/cover", playlistId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(jpg));
        mvc.perform(get(PATH).cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].cover_available").value(true));
    }

    @Test
    void rejectsInvalidAndUnauthorizedCoverRequestsWithoutLosingExistingImage() throws Exception {
        TestUser owner = registerAndLogin();
        TestUser stranger = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Private cover\"}", "Private cover", NOW);
        byte[] png = imageBytes("png", 0x00ff00);
        String oldKey = storeCover(owner, playlistId, "first.png", png);
        byte[] oversized = Arrays.copyOf(png, (int) ImageValidator.MAX_IMAGE_BYTES + 1);

        mvc.perform(coverUpload(playlistId, "fake.jpg", png).cookie(owner.cookie()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.errors.image").value(InvalidImageException.INVALID_FORMAT_OR_SIZE));
        mvc.perform(coverUpload(playlistId, "large.png", oversized).cookie(owner.cookie()))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.errors.image").value(InvalidImageException.INVALID_FORMAT_OR_SIZE));
        mvc.perform(coverUpload(playlistId, "empty.png", new byte[0]).cookie(owner.cookie()))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors.image").value("The file is empty."));
        mvc.perform(multipart(HttpMethod.PUT, PATH + "/{id}/cover", playlistId)
                        .header(HttpHeaders.ORIGIN, ORIGIN).cookie(owner.cookie()))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors.image").value("Select an image."));
        mvc.perform(coverUpload(playlistId, "replacement.png", png).cookie(stranger.cookie()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.errors.playlist").exists());
        mvc.perform(get(PATH + "/{id}/cover", playlistId).cookie(stranger.cookie()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.errors.playlist").exists());
        mvc.perform(coverUpload(playlistId, "replacement.png", png))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(PATH + "/{id}/cover", playlistId))
                .andExpect(status().isUnauthorized());
        mvc.perform(coverUpload(UUID.randomUUID(), "replacement.png", png).cookie(owner.cookie()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errors.playlist").exists());
        mvc.perform(get(PATH + "/{id}/cover", UUID.randomUUID()).cookie(owner.cookie()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errors.playlist").exists());

        assertThat(storedPlaylist(playlistId).coverKey()).isEqualTo(oldKey);
        mvc.perform(get(PATH + "/{id}/cover", playlistId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(content().bytes(png));
    }

    @Test
    void preservesCurrentCoverAndCleansUpAfterAStorageWriteFailure() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Storage failure\"}", "Storage failure", NOW);
        byte[] original = imageBytes("png", 0x00ff00);
        String oldKey = storeCover(owner, playlistId, "first.png", original);
        UUID attemptedCover = UUID.randomUUID();
        String attemptedKey = "covers/playlists/" + playlistId + "/" + attemptedCover + ".png";
        when(ids.newId()).thenReturn(attemptedCover);
        doAnswer(call -> {
            call.callRealMethod();
            throw new StorageException("Cover write failed", null);
        }).when(storage).save(eq(attemptedKey), any(InputStream.class));

        mvc.perform(coverUpload(playlistId, "second.png", imageBytes("png", 0xff0000)).cookie(owner.cookie()))
                .andExpect(status().isInternalServerError());

        assertThat(storage.exists(attemptedKey)).isFalse();
        assertThat(storedPlaylist(playlistId).coverKey()).isEqualTo(oldKey);
        mvc.perform(get(PATH + "/{id}/cover", playlistId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(content().bytes(original));
    }

    @Test
    void keepsCurrentCoverWhenReplacementOrPlaylistDeletionRollsBack() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Rollback\"}", "Rollback", NOW);
        byte[] original = imageBytes("png", 0x00ff00);
        String oldKey = storeCover(owner, playlistId, "first.png", original);
        byte[] replacement = imageBytes("png", 0xff0000);
        UUID attemptedId = UUID.randomUUID();
        String attemptedKey = "covers/playlists/" + playlistId + "/" + attemptedId + ".png";
        when(ids.newId()).thenReturn(attemptedId);

        var transaction = new TransactionTemplate(transactions);
        transaction.executeWithoutResult(status -> {
            try {
                mvc.perform(coverUpload(playlistId, "second.png", replacement).cookie(owner.cookie()))
                        .andExpect(status().isOk());
                playlistRepository.flush();
                assertThat(storage.exists(attemptedKey)).isTrue();
                status.setRollbackOnly();
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });

        assertThat(storage.exists(attemptedKey)).isFalse();
        assertThat(storedPlaylist(playlistId).coverKey()).isEqualTo(oldKey);
        transaction.executeWithoutResult(status -> {
            try {
                mvc.perform(deletePlaylist(playlistId).cookie(owner.cookie())).andExpect(status().isNoContent());
                playlistRepository.flush();
                status.setRollbackOnly();
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        assertThat(storedPlaylist(playlistId).coverKey()).isEqualTo(oldKey);
        mvc.perform(get(PATH + "/{id}/cover", playlistId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(content().bytes(original));
    }

    @Test
    void deletingPlaylistRemovesOnlyItsCover() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Delete this cover\"}", "Delete this cover", NOW);
        UUID otherPlaylistId = create(owner, "{\"name\":\"Keep this cover\"}", "Keep this cover", NOW);
        byte[] png = imageBytes("png", 0x00ff00);
        String deletedKey = storeCover(owner, playlistId, "delete.png", png);
        String keptKey = storeCover(owner, otherPlaylistId, "keep.png", png);
        UUID trackId = insertTrack(owner, "Track");
        insertMembership(playlistId, trackId, 1);
        insertMembership(otherPlaylistId, trackId, 1);

        String audioKey = "audio/" + trackId + ".mp3";
        String trackCoverKey = "covers/" + trackId + ".png";
        jdbc.sql("UPDATE tracks SET cover_key = :cover WHERE id = :id")
                .param("cover", trackCoverKey).param("id", trackId).update();
        storage.save(audioKey, new ByteArrayInputStream(new byte[]{1, 2, 3}));
        storage.save(trackCoverKey, new ByteArrayInputStream(png));
        try {
            mvc.perform(deletePlaylist(playlistId).cookie(owner.cookie())).andExpect(status().isNoContent());

            assertThat(storage.exists(deletedKey)).isFalse();
            assertThat(storage.exists(keptKey)).isTrue();
            assertThat(storage.exists(audioKey)).isTrue();
            assertThat(storage.exists(trackCoverKey)).isTrue();
            assertThat(storedMembership(playlistId)).isEmpty();
            assertThat(storedMembership(otherPlaylistId)).containsExactly(new Membership(trackId, 1));
            mvc.perform(get(PATH + "/{id}/cover", playlistId).cookie(owner.cookie()))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.errors.playlist").exists());
        } finally {
            storage.delete(audioKey);
            storage.delete(trackCoverKey);
        }
    }

    @Test
    void concurrentReplacementsKeepOnlyTheLastCoverFile() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Concurrent covers\"}", "Concurrent covers", NOW);
        String oldKey = storeCover(owner, playlistId, "original.png", imageBytes("png", 0x0000ff));
        byte[] first = imageBytes("png", 0x00ff00);
        byte[] second = imageBytes("png", 0xff0000);
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        when(ids.newId()).thenReturn(firstId, secondId);

        var responses = writeConcurrently(owner, playlistId, coverUpload(playlistId, "first.png", first),
                coverUpload(playlistId, "second.png", second));

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        assertThat(storage.exists(oldKey)).isFalse();
        assertThat(storage.exists("covers/playlists/" + playlistId + "/" + firstId + ".png")).isFalse();
        assertThat(storedPlaylist(playlistId).coverKey()).isEqualTo("covers/playlists/" + playlistId + "/" + secondId + ".png");
        var cover = mvc.perform(get(PATH + "/{id}/cover", playlistId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(Arrays.equals(cover, first) || Arrays.equals(cover, second)).isTrue();
    }

    @Test
    void concurrentReplacementAndPlaylistDeletionLeaveNoCoverFiles() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Delete while replacing\"}", "Delete while replacing", NOW);
        String oldKey = storeCover(owner, playlistId, "first.png", imageBytes("png", 0x00ff00));
        UUID replacementId = UUID.randomUUID();
        when(ids.newId()).thenReturn(replacementId);

        var responses = writeConcurrently(owner, playlistId,
                coverUpload(playlistId, "second.png", imageBytes("png", 0xff0000)), deletePlaylist(playlistId));

        assertThat(responses.getFirst().getStatus()).isIn(200, 404);
        assertThat(responses.getLast().getStatus()).isEqualTo(204);
        assertThat(storage.exists(oldKey)).isFalse();
        assertThat(storage.exists("covers/playlists/" + playlistId + "/" + replacementId + ".png")).isFalse();
        assertNoPlaylists(owner);
    }

    private String storeCover(TestUser owner, UUID playlistId, String filename, byte[] bytes) throws Exception {
        mvc.perform(coverUpload(playlistId, filename, bytes).cookie(owner.cookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(playlistId.toString()))
                .andExpect(jsonPath("$.cover_available").value(true));
        return storedPlaylist(playlistId).coverKey();
    }

    private MockMultipartHttpServletRequestBuilder coverUpload(UUID playlistId, String filename, byte[] bytes) {
        return multipart(HttpMethod.PUT, PATH + "/{id}/cover", playlistId)
                .file(new MockMultipartFile("image", filename, MediaType.APPLICATION_OCTET_STREAM_VALUE, bytes))
                .header(HttpHeaders.ORIGIN, ORIGIN);
    }

    private static byte[] imageBytes(String format, int rgb) throws IOException {
        var image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, rgb);
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, format, bytes);
        return bytes.toByteArray();
    }

    @Test
    void concurrentCoverReadAndPlaylistDeletionReturnACompleteImageOrNotFound() throws Exception {
        TestUser owner = registerAndLogin();
        UUID playlistId = create(owner, "{\"name\":\"Read while deleting\"}", "Read while deleting", NOW);
        byte[] image = imageBytes("png", 0x00ff00);
        String key = storeCover(owner, playlistId, "cover.png", image);

        var responses = writeConcurrently(owner, playlistId,
                get(PATH + "/{id}/cover", playlistId), deletePlaylist(playlistId));

        var read = responses.getFirst();
        assertThat(read.getStatus()).isIn(200, 404);
        if (read.getStatus() == 200) {
            assertThat(read.getContentType()).isEqualTo("image/png");
            assertThat(read.getContentAsByteArray()).containsExactly(image);
        } else {
            assertThat(json.readTree(read.getContentAsString()).at("/errors/playlist").asString())
                    .isEqualTo("Playlist not found.");
        }
        assertThat(responses.getLast().getStatus()).isEqualTo(204);
        assertThat(storage.exists(key)).isFalse();
    }

    private List<MockHttpServletResponse> writeConcurrently(TestUser owner, UUID playlistId,
                                                           AbstractMockHttpServletRequestBuilder<?> firstRequest,
                                                           AbstractMockHttpServletRequestBuilder<?> secondRequest) throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor();
             var connection = dataSource.getConnection();
             var statement = connection.prepareStatement("SELECT id FROM playlists WHERE id = ? FOR UPDATE")) {
            connection.setAutoCommit(false);
            statement.setObject(1, playlistId);
            statement.execute();
            var first = executor.submit(() -> mvc.perform(firstRequest.cookie(owner.cookie()))
                    .andReturn().getResponse());
            var second = executor.submit(() -> mvc.perform(secondRequest.cookie(owner.cookie()))
                    .andReturn().getResponse());

            awaitBlockedRequests(2);
            connection.commit();
            return List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
        }
    }

    private void awaitBlockedRequests(int count) {
        await().atMost(Duration.ofSeconds(15)).until(() -> jdbc.sql("""
                SELECT count(*) FROM pg_stat_activity
                WHERE datname = current_database() AND wait_event_type = 'Lock'
                """).query(Long.class).single() >= count);
    }

    private List<Membership> storedMembership(UUID playlistId) {
        return jdbc.sql("SELECT track_id, position FROM playlist_tracks WHERE playlist_id = :id ORDER BY position")
                .param("id", playlistId)
                .query((row, rowNum) -> new Membership(row.getObject("track_id", UUID.class), row.getLong("position")))
                .list();
    }

    private void seedMemberships(TestUser owner, UUID playlistId, int count) {
        jdbc.sql("""
                WITH seeded_tracks AS (
                    INSERT INTO tracks (id, owner_id, title, author, duration_seconds, audio_key, file_size, format,
                                        created_at)
                    SELECT gen_random_uuid(), :owner, 'Existing', 'Artist', 12.5,
                           'audio/' || gen_random_uuid() || '.mp3', 100, 'MP3', :createdAt
                    FROM generate_series(1, :count)
                    RETURNING id, upload_order
                )
                INSERT INTO playlist_tracks (playlist_id, track_id, position)
                SELECT :playlist, id, row_number() OVER (ORDER BY upload_order) FROM seeded_tracks
                """)
                .param("owner", owner.id()).param("createdAt", OffsetDateTime.parse(NOW.toString()))
                .param("count", count).param("playlist", playlistId).update();
    }

    private MockHttpServletRequestBuilder deletePlaylist(UUID playlistId) {
        return delete(PATH + "/{id}", playlistId).header(HttpHeaders.ORIGIN, ORIGIN);
    }

    private MockHttpServletRequestBuilder removeTrack(UUID playlistId, UUID trackId) {
        return delete(PATH + "/{id}/tracks/{track_id}", playlistId, trackId).header(HttpHeaders.ORIGIN, ORIGIN);
    }

    private MockHttpServletRequestBuilder addTrack(UUID playlistId, UUID trackId) {
        return jsonPost(PATH + "/" + playlistId + "/tracks", "{\"track_id\":\"" + trackId + "\"}");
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

    private void insertMembership(UUID playlistId, UUID trackId, long position) {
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

    private record Membership(UUID trackId, long position) {
    }

    private record StoredPlaylist(UUID owner, String name, String coverKey, Instant createdAt) {
    }
}
