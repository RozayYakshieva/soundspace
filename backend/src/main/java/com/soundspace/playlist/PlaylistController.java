package com.soundspace.playlist;

import com.soundspace.common.ApiErrors;
import com.soundspace.library.TrackResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/playlists")
class PlaylistController {
    private final PlaylistService playlists;

    PlaylistController(PlaylistService playlists) {
        this.playlists = playlists;
    }

    @PostMapping
    ResponseEntity<?> create(@Valid @RequestBody(required = false) CreatePlaylistRequest request) {
        if (request == null) {
            return invalidField("name", CreatePlaylistRequest.NAME_REQUIRED);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(PlaylistResponse.from(playlists.create(request.name())));
    }

    @GetMapping
    List<PlaylistResponse> list() {
        return playlists.list().stream().map(PlaylistResponse::from).toList();
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        playlists.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/tracks")
    List<TrackResponse> listTracks(@PathVariable UUID id) {
        return playlists.listTracks(id).stream().map(TrackResponse::from).toList();
    }

    @PostMapping("/{id}/tracks")
    ResponseEntity<?> addTrack(@PathVariable UUID id, @Valid @RequestBody(required = false) AddPlaylistTrackRequest request) {
        if (request == null) {
            return invalidField("track_id", AddPlaylistTrackRequest.TRACK_REQUIRED);
        }
        var track = playlists.addTrack(id, UUID.fromString(request.trackId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(TrackResponse.from(track));
    }

    @DeleteMapping("/{id}/tracks/{track_id}")
    ResponseEntity<Void> removeTrack(@PathVariable UUID id, @PathVariable("track_id") UUID trackId) {
        playlists.removeTrack(id, trackId);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrors> invalidPlaylist(MethodArgumentNotValidException exception) {
        var errors = new LinkedHashMap<String, String>();
        for (var error : exception.getBindingResult().getFieldErrors()) {
            String field = "trackId".equals(error.getField()) ? "track_id" : error.getField();
            if ("CodePointLength".equals(error.getCode())) {
                errors.put(field, error.getDefaultMessage());
            } else {
                errors.putIfAbsent(field, error.getDefaultMessage());
            }
        }
        return ResponseEntity.unprocessableContent().body(new ApiErrors(errors));
    }

    private ResponseEntity<ApiErrors> invalidField(String field, String message) {
        return ResponseEntity.unprocessableContent().body(ApiErrors.of(field, message));
    }
}
