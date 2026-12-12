package com.soundspace.library;

import com.soundspace.common.ICurrentUser;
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
            @RequestParam(value = "author", required = false) String author) throws IOException {
        UUID owner = currentUser.userId();
        String filename = audio == null ? null : audio.getOriginalFilename();
        long size = audio == null ? 0 : audio.getSize();

        try (InputStream in = audio == null ? InputStream.nullInputStream() : audio.getInputStream()) {
            Track track = library.upload(owner, title, author, filename, size, in);
            return ResponseEntity.status(201).body(TrackResponse.from(track));
        }
    }

    @GetMapping
    List<TrackResponse> list() {
        return library.list(currentUser.userId()).stream().map(TrackResponse::from).toList();
    }
}
