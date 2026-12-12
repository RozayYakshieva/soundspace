package com.soundspace.playlist;

import com.soundspace.common.IClock;
import com.soundspace.common.ICurrentUser;
import com.soundspace.common.IIdGenerator;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlaylistServiceTest {
    private static final UUID ID = UUID.fromString("5b249eff-6013-4f82-a597-34a0dddc6d09");
    private static final UUID OWNER = UUID.fromString("2b089944-58af-4e31-bacb-d874259c6df1");
    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00.123456789Z");

    private final PlaylistRepository repository = mock(PlaylistRepository.class);
    private final ICurrentUser currentUser = mock(ICurrentUser.class);
    private final IIdGenerator ids = mock(IIdGenerator.class);
    private final IClock clock = mock(IClock.class);
    private final PlaylistService service = new PlaylistService(repository, currentUser, ids, clock);

    @Test
    void savesAPlaylistWithGeneratedIdAndAuthenticatedOwner() {
        when(ids.newId()).thenReturn(ID);
        when(currentUser.userId()).thenReturn(OWNER);
        when(clock.now()).thenReturn(NOW);
        when(repository.save(any(Playlist.class))).thenAnswer(call -> call.getArgument(0));

        Playlist created = service.create("  Дорога домой  ");

        assertThat(created.getId()).isEqualTo(ID);
        assertThat(created.ownerId()).isEqualTo(OWNER);
        assertThat(created.name()).isEqualTo("  Дорога домой  ");
        assertThat(created.createdAt()).isEqualTo(Instant.parse("2026-12-13T10:00:00.123456Z"));
        assertThat(created.hasCover()).isFalse();
        verify(repository).save(created);
    }

    @Test
    void listsOnlyThroughTheOwnerScopedQuery() {
        var owned = new Playlist(ID, OWNER, "Дорога домой", NOW);
        when(currentUser.userId()).thenReturn(OWNER);
        when(repository.findByOwnerIdOrderByCreatedAtDescIdAsc(OWNER)).thenReturn(List.of(owned));

        assertThat(service.list()).containsExactly(owned);
        verify(repository).findByOwnerIdOrderByCreatedAtDescIdAsc(OWNER);
    }
}
