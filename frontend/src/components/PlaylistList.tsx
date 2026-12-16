import { useEffect, useRef, useState } from 'react';
import { deletePlaylist, getPlaylistTracks, removeTrackFromPlaylist, type Playlist } from '../api/playlists';
import { PlaylistCoverUpload, type PlaylistCoverUploadHandle } from './PlaylistCoverUpload';
import { AddTracksModal } from './AddTracksModal';
import { ConfirmDialog } from './ConfirmDialogue';
import { usePlayer } from '../PlayerContext';
import { PlayIcon, PauseIcon } from '../icons';

interface Props {
    playlists: Playlist[];
    onChanged: () => void;
}

export function PlaylistList({ playlists, onChanged }: Props) {
    const [expandedId, setExpandedId] = useState<string | null>(null);
    const [tracks, setTracks] = useState<any[]>([]);
    const [loadingTracks, setLoadingTracks] = useState(false);
    const [activePlaylist, setActivePlaylist] = useState<Playlist | null>(null);
    const [openMenuId, setOpenMenuId] = useState<string | null>(null);
    const [deletingId, setDeletingId] = useState<string | null>(null);
    const [playlistToDelete, setPlaylistToDelete] = useState<Playlist | null>(null);
    const [actionError, setActionError] = useState<string | null>(null);
    const coverRefs = useRef<Record<string, PlaylistCoverUploadHandle | null>>({});
    const [playingId, setPlayingId] = useState<string | null>(null);
    const { playTrack, isPlaying, currentPlaylistId } = usePlayer();

    useEffect(() => {
        if (!openMenuId) return;
        function handleClickOutside(e: MouseEvent) {
            if (!(e.target as HTMLElement).closest('.playlist-menu')) {
                setOpenMenuId(null);
            }
        }
        document.addEventListener('mousedown', handleClickOutside);
        return () => document.removeEventListener('mousedown', handleClickOutside);
    }, [openMenuId]);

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

    async function handlePlayPlaylist(playlist: Playlist) {
        setPlayingId(playlist.id);
        try {
            const playlistTracks = await getPlaylistTracks(playlist.id);
            if (playlistTracks.length === 0) {
                setActionError('This playlist has no tracks yet.');
                return;
            }
            setActionError(null);
            playTrack(playlistTracks[0], playlistTracks, playlist.id);
        } catch (err) {
            console.error('Failed to play playlist:', err);
            setActionError('Could not start the playlist.');
        } finally {
            setPlayingId(null);
        }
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

    async function openAddTracksModal(playlist: Playlist) {
        setOpenMenuId(null);
        try {
            const playlistTracks = await getPlaylistTracks(playlist.id);
            if (playlistTracks.length >= 100) {
                setActionError('A playlist cannot contain more than 100 tracks');
                return;
            }
            setActionError(null);
            setActivePlaylist(playlist);
        } catch (err) {
            console.error('Failed to check playlist capacity:', err);
            setActionError('Could not verify playlist capacity');
        }
    }

    function openDeleteDialog(playlist: Playlist) {
        setOpenMenuId(null);
        setPlaylistToDelete(playlist);
    }

    function closeDeleteDialog() {
        if (deletingId) return;
        setPlaylistToDelete(null);
    }

    async function confirmDeletePlaylist() {
        const target = playlistToDelete;
        if (!target || deletingId) return;

        setDeletingId(target.id);
        setActionError(null);
        try {
            await deletePlaylist(target.id);
            if (expandedId === target.id) {
                setExpandedId(null);
                setTracks([]);
            }
            setPlaylistToDelete(null);
            onChanged();
        } catch (err) {
            const msg = err instanceof Error ? err.message : 'Failed to delete playlist';
            setActionError(msg);
        } finally {
            setDeletingId(null);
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
            {actionError && <p className="cover-upload-error">{actionError}</p>}
            <ul className="playlists-grid">
                {playlists.map((pl) => (
                    <li key={pl.id} className="playlist-card">
                        <div className="playlist-menu">
                            <button
                                type="button"
                                className="playlist-menu-btn"
                                aria-label="Playlist actions"
                                aria-expanded={openMenuId === pl.id}
                                onClick={(e) => {
                                    e.stopPropagation();
                                    setOpenMenuId(openMenuId === pl.id ? null : pl.id);
                                }}
                            >
                                ⋮
                            </button>

                            {openMenuId === pl.id && (
                                <div
                                    className="playlist-menu-dropdown"
                                    onClick={(e) => e.stopPropagation()}
                                >
                                    <button
                                        type="button"
                                        className="playlist-menu-item"
                                        onClick={() => openAddTracksModal(pl)}
                                    >
                                        Add tracks
                                    </button>
                                    <button
                                        type="button"
                                        className="playlist-menu-item"
                                        onClick={() => {
                                            setOpenMenuId(null);
                                            coverRefs.current[pl.id]?.open();
                                        }}
                                    >
                                        {pl.cover_available ? 'Change cover' : 'Upload cover'}
                                    </button>
                                    <button
                                        type="button"
                                        className="playlist-menu-item playlist-menu-item--danger"
                                        onClick={() => openDeleteDialog(pl)}
                                    >
                                        {deletingId === pl.id ? 'Deleting…' : 'Delete playlist'}
                                    </button>
                                </div>
                            )}
                        </div>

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
                            <button
                                type="button"
                                className="playlist-card__play"
                                aria-label={currentPlaylistId === pl.id && isPlaying ? `Pause ${pl.name}` : `Play ${pl.name}`}
                                disabled={playingId === pl.id}
                                onClick={(e) => {
                                    e.stopPropagation();
                                    handlePlayPlaylist(pl);
                                }}
                            >
                                {currentPlaylistId === pl.id && isPlaying ? <PauseIcon size={22} /> : <PlayIcon size={22} />}
                            </button>
                        </div>
                        <h3 className="playlist-name">{pl.name}</h3>
                        <time className="playlist-date" dateTime={pl.created_at}>
                            {new Date(pl.created_at).toLocaleDateString('ru-RU')}
                        </time>

                        <PlaylistCoverUpload
                            ref={(el) => { coverRefs.current[pl.id] = el; }}
                            playlistId={pl.id}
                            onUploaded={onChanged}
                            hideButton
                        />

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
            {playlistToDelete && (
                <ConfirmDialog
                    title="Delete this playlist?"
                    message={`"${playlistToDelete.name}" and all its tracks will be permanently removed. This can't be undone.`}
                    confirmLabel="Delete playlist"
                    busy={deletingId === playlistToDelete.id}
                    onConfirm={confirmDeletePlaylist}
                    onCancel={closeDeleteDialog}
                />
            )}
        </>
    );
}