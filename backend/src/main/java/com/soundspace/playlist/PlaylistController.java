package com.soundspace.playlist;

import com.soundspace.common.ApiErrors;
import com.soundspace.library.TrackResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
            return invalidName(CreatePlaylistRequest.NAME_REQUIRED);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(PlaylistResponse.from(playlists.create(request.name())));
    }

    @GetMapping
    List<PlaylistResponse> list() {
        return playlists.list().stream().map(PlaylistResponse::from).toList();
    }

    @GetMapping("/{id}/tracks")
    List<TrackResponse> listTracks(@PathVariable UUID id) {
        return playlists.listTracks(id).stream().map(TrackResponse::from).toList();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrors> invalidPlaylist(MethodArgumentNotValidException exception) {
        var message = exception.getBindingResult().getFieldErrors("name").stream()
                .filter(error -> "CodePointLength".equals(error.getCode()))
                .findFirst()
                .orElseGet(() -> exception.getBindingResult().getFieldError("name"))
                .getDefaultMessage();
        return invalidName(message);
    }

    private ResponseEntity<ApiErrors> invalidName(String message) {
        return ResponseEntity.unprocessableContent().body(ApiErrors.of("name", message));
    }
}
