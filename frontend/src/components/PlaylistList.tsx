import { useState } from 'react';
import { getPlaylistTracks, removeTrackFromPlaylist, type Playlist } from '../api/playlists';
import { PlaylistCoverUpload } from './PlaylistCoverUpload';
import { AddTracksModal } from './AddTracksModal';

interface Props {
    playlists: Playlist[];
    onChanged: () => void;
}

export function PlaylistList({ playlists, onChanged }: Props) {
    const [expandedId, setExpandedId] = useState<string | null>(null);
    const [tracks, setTracks] = useState<any[]>([]);
    const [loadingTracks, setLoadingTracks] = useState(false);
    const [activePlaylist, setActivePlaylist] = useState<Playlist | null>(null);

    async function loadTracks(playlistId: string) {
        setLoadingTracks(true);
        try {
            const tracksData = await getPlaylistTracks(playlistId);
            setTracks(tracksData);
        } catch (err) {
            console.error('Failed to load tracks:', err);
            setTracks([]);
        } finally {
            setLoadingTracks(false);
        }
    }

    async function toggleExpand(playlist: Playlist) {
        if (expandedId === playlist.id) {
            setExpandedId(null);
            setTracks([]);
            return;
        }
        setExpandedId(playlist.id);
        await loadTracks(playlist.id);
    }

    async function handleRemoveTrack(playlistId: string, trackId: string) {
        try {
            await removeTrackFromPlaylist(playlistId, trackId);
            setTracks((prev) => prev.filter((t) => t.id !== trackId));
            onChanged();
        } catch (err) {
            console.error('Failed to remove track:', err);
        }
    }

    if (playlists.length === 0) {
        return (
            <div className="playlists-empty">
                <p>You don't have any playlists yet.</p>
                <p className="playlists-hint">Create your first one — it will appear here.</p>
            </div>
        );
    }

    return (
        <>
            <ul className="playlists-grid">
                {playlists.map((pl) => (
                    <li key={pl.id} className="playlist-card">
                        <div
                            className="playlist-cover"
                            onClick={() => toggleExpand(pl)}
                            style={{ cursor: 'pointer' }}
                        >
                            {pl.cover_available ? (
                                <img
                                    className="playlist-cover-img"
                                    src={`/api/v1/playlists/${pl.id}/cover`}
                                    alt={pl.name}
                                />
                            ) : (
                                <span className="playlist-cover-placeholder">🎵</span>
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
                                Add tracks
                            </button>
                        </div>
                        {expandedId === pl.id && (
                            <div className="playlist-tracks">
                                <h4 className="playlist-tracks-title">Tracks in playlist</h4>
                                {loadingTracks ? (
                                    <p className="playlist-tracks-loading">Loading...</p>
                                ) : tracks.length === 0 ? (
                                    <p className="playlist-tracks-empty">No tracks yet</p>
                                ) : (
                                    <ul className="playlist-tracks-list">
                                        {tracks.map((track) => (
                                            <li key={track.id} className="playlist-track-item">
                                                <div className="playlist-track-info">
                                                    <strong>{track.title}</strong>
                                                    <span>{track.author}</span>
                                                </div>
                                                <button
                                                    type="button"
                                                    className="remove-track-btn"
                                                    onClick={() => handleRemoveTrack(pl.id, track.id)}
                                                    title="Remove track"
                                                >
                                                    ×
                                                </button>
                                            </li>
                                        ))}
                                    </ul>
                                )}
                            </div>
                        )}
                    </li>
                ))}
            </ul>
            {activePlaylist && (
                <AddTracksModal
                    playlistId={activePlaylist.id}
                    playlistName={activePlaylist.name}
                    onAdded={() => {
                        onChanged();
                        if (expandedId === activePlaylist.id) {
                            loadTracks(activePlaylist.id);
                        }
                    }}
                    onClose={() => {
                        setActivePlaylist(null);
                        if (expandedId === activePlaylist.id) {
                            loadTracks(activePlaylist.id);
                        }
                    }}
                />
            )}
        </>
    );
}