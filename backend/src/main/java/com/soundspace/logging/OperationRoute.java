package com.soundspace.logging;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.RequestPath;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.UUID;

import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.HEAD;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

enum OperationRoute {
    REGISTER(POST, "/auth/register", "auth.register"),
    LOGIN(POST, "/auth/login", "auth.login"),
    SESSION(GET, "/auth/session", "auth.session"),
    LOGOUT(POST, "/auth/logout", "auth.logout"),
    UPLOAD_TRACK(POST, "/tracks", "track.upload"),
    LIST_TRACKS(GET, "/tracks", "track.list"),
    UPDATE_TRACK(PATCH, "/tracks/{id}", "track.update_metadata"),
    DELETE_TRACK(DELETE, "/tracks/{id}", "track.delete"),
    STREAM_TRACK(GET, "/tracks/{id}/stream", "track.stream"),
    SET_TRACK_COVER(PUT, "/tracks/{id}/cover", "track.cover.set"),
    GET_TRACK_COVER(GET, "/tracks/{id}/cover", "track.cover.get"),
    CREATE_PLAYLIST(POST, "/playlists", "playlist.create"),
    LIST_PLAYLISTS(GET, "/playlists", "playlist.list"),
    DELETE_PLAYLIST(DELETE, "/playlists/{id}", "playlist.delete"),
    LIST_PLAYLIST_TRACKS(GET, "/playlists/{id}/tracks", "playlist.track.list"),
    ADD_PLAYLIST_TRACK(POST, "/playlists/{id}/tracks", "playlist.track.add"),
    REMOVE_PLAYLIST_TRACK(DELETE, "/playlists/{id}/tracks/{track_id}", "playlist.track.remove"),
    SET_PLAYLIST_COVER(PUT, "/playlists/{id}/cover", "playlist.cover.set"),
    GET_PLAYLIST_COVER(GET, "/playlists/{id}/cover", "playlist.cover.get"),
    SEARCH(GET, "/search", "search.tracks"),
    COUNT_PLAY(POST, "/tracks/{id}/plays", "playback.count");

    private static final OperationRoute[] ROUTES = values();

    private final HttpMethod method;
    private final PathPattern path;
    private final String operation;

    OperationRoute(HttpMethod method, String path, String operation) {
        this.method = method;
        this.path = PathPatternParser.defaultInstance.parse("/api/v1" + path);
        this.operation = operation;
    }

    static Match match(HttpServletRequest request) {
        try {
            var path = RequestPath.parse(request.getRequestURI(), request.getContextPath()).pathWithinApplication();
            String method = HEAD.matches(request.getMethod()) ? GET.name() : request.getMethod();
            for (var route : ROUTES) {
                if (route.method.matches(method)) {
                    var match = route.path.matchAndExtract(path);
                    if (match != null) {
                        return new Match(route.operation, objectId(match.getUriVariables().get("id")));
                    }
                }
            }
        } catch (IllegalArgumentException ignored) {
            // Let Spring handle malformed paths.
        }
        return null;
    }

    private static UUID objectId(String id) {
        try {
            return id == null ? null : UUID.fromString(id.trim());
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    record Match(String operation, UUID objectId) {
    }
}
