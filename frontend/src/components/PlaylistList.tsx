import { useState } from 'react';
import type { Playlist } from '../api/playlists';
import { getPlaylistCoverUrl } from '../api/playlists';
import { PlaylistCoverUpload } from './PlaylistCoverUpload';
import { AddTracksModal } from './AddTracksModal';

interface Props {
    playlists: Playlist[];
    onChanged: () => void;
}

export function PlaylistList({ playlists, onChanged }: Props) {
    const [activePlaylist, setActivePlaylist] = useState<Playlist | null>(null);

    if (playlists.length === 0) {
        return (
            <div className="playlists-empty">
                <p>У вас пока нет плейлистов.</p>
                <p className="playlists-hint">Создайте первый — он появится здесь.</p>
            </div>
        );
    }

    return (
        <>
            <ul className="playlists-grid">
                {playlists.map((pl) => (
                    <li key={pl.id} className="playlist-card">
                        <div className="playlist-cover">
                            {pl.cover_available ? (
                                <img
                                    src={getPlaylistCoverUrl(pl.id)}
                                    alt={pl.name}
                                    className="playlist-cover-img"
                                />
                            ) : (
                                <span className="playlist-cover-placeholder">📁</span>
                            )}
                        </div>
                        <h3 className="playlist-name">{pl.name}</h3>
                        <time className="playlist-date" dateTime={pl.created_at}>
                            {new Date(pl.created_at).toLocaleDateString('ru-RU')}
                        </time>
                        <div className="playlist-actions">
                            <PlaylistCoverUpload
                                playlistId={pl.id}
                                onUploaded={onChanged}
                            />
                            <button
                                type="button"
                                className="add-tracks-btn"
                                onClick={() => setActivePlaylist(pl)}
                            >
                                Добавить треки
                            </button>
                        </div>
                    </li>
                ))}
            </ul>

            {activePlaylist && (
                <AddTracksModal
                    playlistId={activePlaylist.id}
                    playlistName={activePlaylist.name}
                    onClose={() => setActivePlaylist(null)}
                    onAdded={() => {
                        setActivePlaylist(null);
                        onChanged();
                    }}
                />
            )}
        </>
    );
}