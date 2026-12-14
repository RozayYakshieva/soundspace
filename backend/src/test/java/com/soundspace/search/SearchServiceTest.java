package com.soundspace.search;

import com.soundspace.library.AudioFormat;
import com.soundspace.library.Track;
import com.soundspace.library.TrackRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class SearchServiceTest {

    private static final UUID OWNER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID TRACK_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private final TrackRepository tracks = mock(TrackRepository.class);
    private final SearchService service = new SearchService(tracks);

    private static Track track(String title, String author) {
        return new Track(TRACK_ID, OWNER, title, author, BigDecimal.ONE,
                "audio/" + TRACK_ID + ".mp3", 1000, AudioFormat.MP3, Instant.parse("2026-12-13T10:00:00Z"));
    }

    private void libraryContains(Track... library) {
        when(tracks.findByOwnerIdOrderByUploadOrderDesc(OWNER)).thenReturn(List.of(library));
    }

    // F_Search_1, F_Search_2
    @Test
    void findsPartOfTitleIgnoringCase() {
        Track match = track("Trance Night", "DJ One");
        libraryContains(match, track("Other", "DJ Two"));

        assertEquals(List.of(match), service.search(OWNER, "TRA"));
    }

    @Test
    void ignoresCaseOfCyrillicLetters() {
        Track match = track("Привет, мир", "Анна");
        libraryContains(match);

        assertEquals(List.of(match), service.search(OWNER, "ПРИВЕТ"));
        assertEquals(List.of(match), service.search(OWNER, "анн"));
    }

    // F_Search_4
    @Test
    void findsPartOfAuthorIgnoringCase() {
        Track match = track("Song", "Luna Vale");
        libraryContains(match, track("Song 2", "Other"));

        assertEquals(List.of(match), service.search(OWNER, "VALE"));
    }

    // F_Search_3
    @Test
    void returnsEmptyListWhenNothingMatches() {
        libraryContains(track("Song", "Artist"));

        assertEquals(List.of(), service.search(OWNER, "zzz"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void blankQueryReturnsNothingWithoutReadingTheLibrary(String query) {
        assertEquals(List.of(), service.search(OWNER, query));

        verifyNoInteractions(tracks);
    }

    @Test
    void wildcardCharactersAreTreatedAsPlainText() {
        Track percent = track("100% Hits", "Band");
        Track underscore = track("a_b", "Band2");
        libraryContains(track("Song", "Artist"), percent, underscore);

        assertEquals(List.of(percent), service.search(OWNER, "%"));
        assertEquals(List.of(underscore), service.search(OWNER, "_"));
    }

    @Test
    void keepsOrderFromRepository() {
        Track newer = track("Alpha", "X");
        Track older = track("Beta", "Y");
        libraryContains(newer, older);

        assertEquals(List.of(newer, older), service.search(OWNER, "a"));
    }

    @Test
    void trimsQuery() {
        Track match = track("Trance", "DJ");
        libraryContains(match);

        assertEquals(List.of(match), service.search(OWNER, "  tra  "));
    }

    @Test
    void asksRepositoryOnlyForTheGivenOwner() {
        libraryContains(track("Song", "A"));

        service.search(OWNER, "so");

        verify(tracks).findByOwnerIdOrderByUploadOrderDesc(OWNER);
        verifyNoMoreInteractions(tracks);
    }
}
