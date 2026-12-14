package com.soundspace.search;

import com.soundspace.library.Track;
import com.soundspace.library.TrackRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
class SearchService {

    private final TrackRepository tracks;

    SearchService(TrackRepository tracks) {
        this.tracks = tracks;
    }

    List<Track> search(UUID ownerId, String query) {
        String needle = normalize(query);
        if (needle.isEmpty()) {
            return List.of();
        }
        return tracks.findByOwnerIdOrderByUploadOrderDesc(ownerId).stream()
                .filter(track -> normalize(track.getTitle()).contains(needle)
                        || normalize(track.getAuthor()).contains(needle))
                .toList();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    }
}
