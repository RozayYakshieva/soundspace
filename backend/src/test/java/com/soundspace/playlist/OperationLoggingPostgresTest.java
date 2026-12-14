package com.soundspace.playlist;

import com.soundspace.SoundSpaceApplication;
import com.soundspace.common.ITokenGenerator;
import com.soundspace.storage.FileStorage;
import com.soundspace.storage.StorageException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(classes = SoundSpaceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PlaylistTestDatabase.class)
@EnabledIfSystemProperty(named = "soundspace.integration", matches = "true")
@ExtendWith(OutputCaptureExtension.class)
class OperationLoggingPostgresTest {
    private static final String ORIGIN = "http://127.0.0.1:5173";
    private static final String PASSWORD = "private-pass-51";
    private static final String AUDIO_MARKER = "private-audio-content-51";
    private static final String FILENAME = "private-filename-51.wav";
    private static final String AUTH_HEADER = "Bearer private-authorization-51";

    @TempDir
    static Path mediaDirectory;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("storage.media-path", () -> mediaDirectory.toString());
        registry.add("spring.servlet.multipart.max-file-size", () -> "32KB");
    }

    @LocalServerPort
    private int port;
    @Autowired
    private JsonMapper json;
    @Autowired
    private JdbcClient jdbc;
    @MockitoSpyBean
    private FileStorage storage;
    @MockitoSpyBean
    private ITokenGenerator tokens;

    private final HttpClient client = HttpClient.newHttpClient();
    private final List<UUID> createdUsers = new ArrayList<>();

    @AfterEach
    void removeTestUsers() {
        for (UUID id : createdUsers) {
            jdbc.sql("DELETE FROM playlists WHERE owner_id = :id").param("id", id).update();
            jdbc.sql("DELETE FROM tracks WHERE owner_id = :id").param("id", id).update();
            jdbc.sql("DELETE FROM users WHERE id = :id").param("id", id).update();
        }
    }

    @Test
    void logsRegistrationLoginAndLogoutWithoutCredentials(CapturedOutput output) throws Exception {
        String email = newEmail();
        UUID userId = register(email, output);
        var duplicate = exchange(jsonPost("/auth/register", registration(email)), "auth.register", 409, output);
        assertIds(duplicate, null, null);
        var badLogin = exchange(jsonPost("/auth/login", credentials(email, "wrong-password-51")),
                "auth.login", 401, output);
        assertIds(badLogin, null, null);

        String cookie = login(email, userId, output);
        var session = exchange(request("/auth/session").header("Cookie", cookie).GET().build(),
                "auth.session", 200, output);
        assertIds(session, userId, null);
        var logout = exchange(request("/auth/logout").header("Cookie", cookie)
                .POST(HttpRequest.BodyPublishers.noBody()).build(), "auth.logout", 204, output);
        assertIds(logout, userId, null);
        var expired = exchange(request("/auth/session").header("Cookie", cookie).GET().build(),
                "auth.session", 401, output);
        assertIds(expired, null, null);

        String passwordHash = jdbc.sql("SELECT password_hash FROM users WHERE id = :id")
                .param("id", userId).query(String.class).single();
        assertThat(output.getAll()).doesNotContain(PASSWORD, "wrong-password-51", email, passwordHash,
                cookie, cookie.substring(cookie.indexOf('=') + 1), AUTH_HEADER);
    }

    @Test
    void malformedCookieDoesNotAppearInTomcatOutput(CapturedOutput output) throws Exception {
        String marker = "private-malformed-cookie-51";
        var result = exchange(request("/auth/session").header("Cookie", "SOUNDSPACE_SESSION=" + marker + ",invalid")
                .GET().build(), "auth.session", 401, output);

        assertIds(result, null, null);
        assertThat(output.getAll()).doesNotContain(marker);
    }

    @Test
    void reportsVerifiedUserWhenSessionInsertIsRejected(CapturedOutput output) throws Exception {
        String email = newEmail();
        UUID userId = register(email, output);
        String cookie = login(email, userId, output);
        String token = cookie.substring(cookie.indexOf('=') + 1);
        String tokenHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8)));
        doReturn(token).when(tokens).newToken();

        var result = exchange(jsonPost("/auth/login", credentials(email, PASSWORD)), "auth.login", 500, output);

        assertIds(result, userId, null);
        assertThat(result.response().headers().firstValue("set-cookie")).isEmpty();
        assertThat(jdbc.sql("SELECT count(*) FROM sessions WHERE user_id = :id")
                .param("id", userId).query(Integer.class).single()).isEqualTo(1);
        assertSafeDiagnostic(output, result, "org.hibernate.orm.jdbc.error");
        assertThat(output.getAll()).doesNotContain(PASSWORD, token, tokenHash, "duplicate key value");
    }

    @Test
    void logsUploadPlayCountingAndTrackDeletion(CapturedOutput output) throws Exception {
        var owner = account(output);
        UUID trackId = upload(owner, output);
        String streamPath = "/tracks/" + trackId + "/stream";
        assertIds(exchange(request(streamPath).header("Cookie", owner.cookie()).header("Range", "bytes=0-23")
                .GET().build(), "track.stream", 206, output), owner.id(), trackId);
        assertIds(exchange(request(streamPath).header("Cookie", owner.cookie()).header("Range", "bytes=99999-")
                .GET().build(), "track.stream", 416, output), owner.id(), trackId);
        UUID playbackId = UUID.randomUUID();
        var play = jsonPost("/tracks/" + trackId + "/plays", ended(playbackId), owner.cookie());

        for (int attempt = 0; attempt < 2; attempt++) {
            var result = exchange(play, "playback.count", 200, output);
            assertIds(result, owner.id(), trackId);
            assertThat(json.readTree(result.response().body()).path("play_count").asInt()).isEqualTo(1);
        }
        var invalidPlay = exchange(jsonPost("/tracks/" + trackId + "/plays", "{}", owner.cookie()),
                "playback.count", 422, output);
        assertIds(invalidPlay, owner.id(), trackId);

        var deletion = exchange(request("/tracks/" + trackId).header("Cookie", owner.cookie()).DELETE().build(),
                "track.delete", 204, output);
        assertIds(deletion, owner.id(), trackId);
        assertThat(jdbc.sql("SELECT count(*) FROM tracks WHERE id = :id")
                .param("id", trackId).query(Integer.class).single()).isZero();
        assertThat(output.getAll()).doesNotContain(AUDIO_MARKER, FILENAME, playbackId.toString(), owner.cookie());
    }

    @Test
    void logsPlaylistCreationDeletionAndDeniedRequests(CapturedOutput output) throws Exception {
        var owner = account(output);
        var stranger = account(output);
        var created = exchange(jsonPost("/playlists", "{\"name\":\"private-playlist-name-51\"}", owner.cookie()),
                "playlist.create", 201, output);
        UUID playlistId = responseId(created);
        assertIds(created, owner.id(), playlistId);
        String path = "/playlists/" + playlistId;

        assertIds(exchange(request(path).DELETE().build(), "playlist.delete", 401, output), null, playlistId);
        assertIds(exchange(request(path).header("Cookie", stranger.cookie()).DELETE().build(),
                "playlist.delete", 403, output), stranger.id(), playlistId);
        assertIds(exchange(request(path, "https://invalid.example").header("Cookie", owner.cookie()).DELETE().build(),
                "playlist.delete", 403, output), owner.id(), playlistId);
        assertIds(exchange(request(path).header("Cookie", owner.cookie()).DELETE().build(),
                "playlist.delete", 204, output), owner.id(), playlistId);
        assertIds(exchange(request(path).header("Cookie", owner.cookie()).DELETE().build(),
                "playlist.delete", 404, output), owner.id(), playlistId);
        assertThat(output.getAll()).doesNotContain("private-playlist-name-51", "https://invalid.example");
    }

    @Test
    void logsValidationBeforeTheControllerWithoutLoggingRequestData(CapturedOutput output) throws Exception {
        var owner = account(output);
        String marker = "PrivateMalformedJsonToken";
        var unreadableJson = exchange(jsonPost("/auth/login", "{\"password\":" + marker + "}"),
                "auth.login", 400, output);
        assertIds(unreadableJson, null, null);
        assertSafeDiagnostic(output, unreadableJson,
                "org.springframework.web.servlet.mvc.support.DefaultHandlerExceptionResolver");
        assertIds(exchange(request("/tracks/unparseable-private-reference").header("Cookie", owner.cookie())
                .DELETE().build(), "track.delete", 400, output), owner.id(), null);
        UUID rejectedId = UUID.randomUUID();
        assertIds(exchange(request("/tracks/" + rejectedId + ";private-matrix-value").header("Cookie", owner.cookie())
                .DELETE().build(), "track.delete", 400, output), null, rejectedId);

        byte[] oversized = new byte[33_000];
        System.arraycopy(AUDIO_MARKER.getBytes(StandardCharsets.UTF_8), 0, oversized, 0, AUDIO_MARKER.length());
        assertIds(exchange(multipartUpload(owner, oversized), "track.upload", 413, output), owner.id(), null);
        var invalidFile = multipartUpload(owner, AUDIO_MARKER.getBytes(StandardCharsets.UTF_8));
        assertIds(exchange(invalidFile, "track.upload", 415, output), owner.id(), null);

        assertThat(output.getAll()).doesNotContain(marker, "unparseable-private-reference", "private-matrix-value",
                AUDIO_MARKER, FILENAME);
    }

    @Test
    void correlatesStorageDiagnosticsWithTheFailedOperation(CapturedOutput output) throws Exception {
        var owner = account(output);
        String privateDetails = "private-cause-51: " + AUDIO_MARKER;
        doThrow(new StorageException(privateDetails, new IOException(FILENAME))).when(storage).save(any(), any());

        var result = exchange(multipartUpload(owner, wav()), "track.upload", 500, output);
        assertIds(result, owner.id(), null);
        assertThat(jsonLogs(output)).anySatisfy(log -> {
            assertThat(log.path("message").asString()).isEqualTo("Ошибка файлового хранилища");
            assertThat(log.path("request_id").asString()).isEqualTo(result.event().path("request_id").asString());
        });
        assertThat(output.getAll()).doesNotContain(privateDetails, AUDIO_MARKER, FILENAME);
    }

    @Test
    void logsPlayCountingFailureWhenTheDatabaseRollsBack(CapturedOutput output) throws Exception {
        var owner = account(output);
        UUID trackId = upload(owner, output);
        assertThat(jdbc.sql("SHOW server_version_num").query(Integer.class).single() / 10_000).isEqualTo(17);
        jdbc.sql("UPDATE tracks SET play_count = 2147483647 WHERE id = :id").param("id", trackId).update();

        var result = exchange(jsonPost("/tracks/" + trackId + "/plays", ended(UUID.randomUUID()), owner.cookie()),
                "playback.count", 500, output);
        assertIds(result, owner.id(), trackId);
        assertThat(jdbc.sql("SELECT count(*) FROM counted_plays WHERE track_id = :id")
                .param("id", trackId).query(Integer.class).single()).isZero();
        assertThat(output.getAll()).doesNotContain("integer out of range");
    }

    @Test
    void unhandledErrorsDoNotPrintExceptionDetails(CapturedOutput output) throws Exception {
        var owner = account(output);
        String privateDetails = "private-unhandled-51 " + PASSWORD + " " + owner.cookie();
        doThrow(new IllegalStateException(privateDetails)).when(storage).save(any(), any());

        var result = exchange(multipartUpload(owner, wav()), "track.upload", 500, output);
        assertIds(result, owner.id(), null);
        assertThat(result.event().path("exception_type").asString()).isEqualTo(IllegalStateException.class.getName());
        assertThat(output.getAll()).doesNotContain(privateDetails, PASSWORD, owner.cookie());
    }

    private Account account(CapturedOutput output) throws Exception {
        String email = newEmail();
        UUID id = register(email, output);
        return new Account(id, login(email, id, output));
    }

    private UUID register(String email, CapturedOutput output) throws Exception {
        var result = exchange(jsonPost("/auth/register", registration(email)), "auth.register", 201, output);
        UUID id = responseId(result);
        createdUsers.add(id);
        assertIds(result, id, id);
        return id;
    }

    private String login(String email, UUID id, CapturedOutput output) throws Exception {
        var result = exchange(jsonPost("/auth/login", credentials(email, PASSWORD)), "auth.login", 200, output);
        assertIds(result, id, null);
        return result.response().headers().firstValue("set-cookie").orElseThrow().split(";", 2)[0];
    }

    private UUID upload(Account owner, CapturedOutput output) throws Exception {
        var result = exchange(multipartUpload(owner, wav()), "track.upload", 201, output);
        UUID id = responseId(result);
        assertIds(result, owner.id(), id);
        return id;
    }

    private HttpRequest.Builder request(String path) {
        return request(path, ORIGIN);
    }

    private HttpRequest.Builder request(String path, String origin) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1" + path))
                .timeout(Duration.ofSeconds(15)).header("Origin", origin).header("Authorization", AUTH_HEADER);
    }

    private HttpRequest jsonPost(String path, String body) {
        return request(path).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private HttpRequest jsonPost(String path, String body, String cookie) {
        return request(path).header("Content-Type", "application/json").header("Cookie", cookie)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private HttpRequest multipartUpload(Account owner, byte[] bytes) {
        String boundary = UUID.randomUUID().toString();
        String prefix = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"title\"\r\n\r\nUpload test\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"author\"\r\n\r\nTest Artist\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"audio\"; filename=\"" + FILENAME + "\"\r\n"
                + "Content-Type: audio/wav\r\n\r\n";
        return request("/tracks").header("Cookie", owner.cookie())
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.concat(HttpRequest.BodyPublishers.ofString(prefix),
                        HttpRequest.BodyPublishers.ofByteArray(bytes),
                        HttpRequest.BodyPublishers.ofString("\r\n--" + boundary + "--\r\n"))).build();
    }

    private LoggedResponse exchange(HttpRequest request, String operation, int status, CapturedOutput output)
            throws Exception {
        int previous = operationLogs(output).size();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as("%s %s", request.method(), request.uri()).isEqualTo(status);
        await().untilAsserted(() -> assertThat(operationLogs(output)).hasSize(previous + 1));
        var logs = operationLogs(output);
        var event = logs.getLast();
        assertThat(event.path("operation").asString()).isEqualTo(operation);
        assertThat(event.path("outcome").asString()).isEqualTo(status < 300 ? "success" : "failure");
        if (status != 500 || event.has("http_status")) {
            assertThat(event.path("http_status").asInt()).isEqualTo(status);
        }
        assertThat(event.path("request_id").asString()).isEqualTo(UUID.fromString(
                event.path("request_id").asString()).toString());
        assertThat(logs).extracting(log -> log.path("request_id").asString()).doesNotHaveDuplicates();
        return new LoggedResponse(response, event);
    }

    private List<JsonNode> operationLogs(CapturedOutput output) {
        return jsonLogs(output).stream().filter(log -> log.has("operation")).toList();
    }

    private void assertSafeDiagnostic(CapturedOutput output, LoggedResponse result, String source) {
        assertThat(jsonLogs(output)).anySatisfy(log -> {
            assertThat(log.path("source_logger").asString()).isEqualTo(source);
            assertThat(log.path("request_id").asString()).isEqualTo(result.event().path("request_id").asString());
            assertThat(log.path("message").asString()).isEqualTo("Server diagnostic");
            assertThat(log.has("stack_trace")).isFalse();
        });
    }

    private List<JsonNode> jsonLogs(CapturedOutput output) {
        return output.getAll().lines().map(String::strip).filter(line -> line.startsWith("{") && line.endsWith("}"))
                .map(json::readTree).toList();
    }

    private UUID responseId(LoggedResponse result) {
        return UUID.fromString(json.readTree(result.response().body()).path("id").asString());
    }

    private void assertIds(LoggedResponse result, UUID userId, UUID objectId) {
        assertId(result.event(), "user_id", userId);
        assertId(result.event(), "object_id", objectId);
    }

    private void assertId(JsonNode event, String key, UUID id) {
        if (id == null) {
            assertThat(event.has(key)).as(key).isFalse();
        } else {
            assertThat(event.path(key).asString()).as(key).isEqualTo(id.toString());
        }
    }

    private static String newEmail() {
        return UUID.randomUUID() + "@logging-test.example";
    }

    private static String registration(String email) {
        return "{\"email\":\"%s\",\"name\":\"Logging test\",\"password\":\"%s\"}".formatted(email, PASSWORD);
    }

    private static String credentials(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private static String ended(UUID playbackId) {
        return "{\"playback_id\":\"%s\",\"event\":\"ended\"}".formatted(playbackId);
    }

    private static byte[] wav() throws IOException {
        byte[] samples = new byte[8000];
        System.arraycopy(AUDIO_MARKER.getBytes(StandardCharsets.UTF_8), 0, samples, 0, AUDIO_MARKER.length());
        var format = new javax.sound.sampled.AudioFormat(8000f, 8, 1, true, false);
        try (var stream = new AudioInputStream(new ByteArrayInputStream(samples), format, samples.length);
             var out = new ByteArrayOutputStream()) {
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, out);
            return out.toByteArray();
        }
    }

    private record Account(UUID id, String cookie) {
    }

    private record LoggedResponse(HttpResponse<String> response, JsonNode event) {
    }
}
