package com.soundspace.library;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.soundspace.common.ICurrentUser;
import com.soundspace.logging.OperationLogContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRange;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tracks")
class TrackController {

    private final LibraryService library;
    private final ICurrentUser currentUser;

    TrackController(LibraryService library, ICurrentUser currentUser) {
        this.library = library;
        this.currentUser = currentUser;
    }

    // Все параметры required=false: отсутствие поля должно дать наше сообщение (422), а не общий 400 от Spring
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<TrackResponse> upload(
            @RequestParam(value = "audio", required = false) MultipartFile audio,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "author", required = false) String author,
            HttpServletRequest request) throws IOException {
        UUID owner = currentUser.userId();
        String filename = audio == null ? null : audio.getOriginalFilename();
        long size = audio == null ? 0 : audio.getSize();

        try (InputStream in = audio == null ? InputStream.nullInputStream() : audio.getInputStream()) {
            Track track = library.upload(owner, title, author, filename, size, in);
            OperationLogContext.identifyObject(request, track.getId());
            return ResponseEntity.status(201).body(TrackResponse.from(track));
        }
    }

    @GetMapping
    List<TrackResponse> list() {
        return library.list(currentUser.userId()).stream().map(TrackResponse::from).toList();
    }

    @PatchMapping("/{id}")
    TrackResponse update(@PathVariable UUID id, @RequestBody UpdateTrackRequest request) {
        Track track = library.updateMetadata(currentUser.userId(), id, request.genre(), request.albumTitle());
        return TrackResponse.from(track);
    }

    @PutMapping(value = "/{id}/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    TrackResponse setCover(
            @PathVariable UUID id,
            @RequestParam(value = "image", required = false) MultipartFile image) throws IOException {
        UUID owner = currentUser.userId();
        String filename = image == null ? null : image.getOriginalFilename();
        long size = image == null ? 0 : image.getSize();

        try (InputStream in = image == null ? InputStream.nullInputStream() : image.getInputStream()) {
            return TrackResponse.from(library.setCover(owner, id, filename, size, in));
        }
    }

    // Обложки нет: 404, клиент показывает изображение-заглушку
    @GetMapping("/{id}/cover")
    ResponseEntity<Resource> cover(@PathVariable UUID id) {
        TrackCover cover = library.openCover(currentUser.userId(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(cover.format().mimeType()))
                .body(cover.resource());
    }

    @GetMapping("/{id}/stream")
    ResponseEntity<Resource> stream(
            @PathVariable UUID id,
            @RequestHeader HttpHeaders requestHeaders) throws IOException {
        TrackAudio audio = library.openAudio(currentUser.userId(), id);
        Resource resource = audio.resource();

        if (requestHeaders.getFirst(HttpHeaders.RANGE) != null
                && !isRangeSatisfiable(requestHeaders, resource)) {
            return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .header(HttpHeaders.CONTENT_RANGE, "bytes */" + resource.contentLength())
                    .build();
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(audio.format().mimeType()))
                .body(resource);
    }

    private boolean isRangeSatisfiable(HttpHeaders headers, Resource resource) {
        try {
            return !HttpRange.toResourceRegions(headers.getRange(), resource).isEmpty();
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        library.delete(currentUser.userId(), id);
        return ResponseEntity.noContent().build();
    }

    record UpdateTrackRequest(String genre, @JsonProperty("album_title") String albumTitle) {
    }
}
