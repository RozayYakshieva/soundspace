import type { Playlist } from '../api/playlists';

interface Props {
    playlists: Playlist[];
}

export function PlaylistList({ playlists }: Props) {
    if (playlists.length === 0) {
        return (
            <div className="playlists-empty">
                <p>You don't have any playlists yet.</p>
                <p className="playlists-hint">Create your first one — it will appear here.</p>
            </div>
        );
    }

    return (
        <ul className="playlists-grid">
            {playlists.map((pl) => (
                <li key={pl.id} className="playlist-card">
                    <div className="playlist-cover">
                        {pl.cover_available ? '🎵' : '📁'}
                    </div>
                    <h3 className="playlist-name">{pl.name}</h3>
                    <time className="playlist-date" dateTime={pl.created_at}>
                        {new Date(pl.created_at).toLocaleDateString('ru-RU')}
                    </time>
                </li>
            ))}
        </ul>
    );
}