import { useState, useEffect } from 'react';
import { listTracks, type Track } from '../api';
import { addTrackToPlaylist } from '../api/playlists';

interface Props {
    playlistId: string;
    playlistName: string;
    onClose: () => void;
    onAdded: () => void;
}

export function AddTracksModal({ playlistId, playlistName, onClose, onAdded }: Props) {
    const [tracks, setTracks] = useState<Track[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [adding, setAdding] = useState<string | null>(null);

    useEffect(() => {
        const controller = new AbortController();
        let mounted = true;
        listTracks(controller.signal)
            .then((data) => { if (mounted) setTracks(data); })
            .catch((err) => {
                if (mounted && err.name !== 'AbortError') {
                    setError('Не удалось загрузить треки');
                }
            })
            .finally(() => { if (mounted) setLoading(false); });
        return () => { mounted = false; controller.abort(); };
    }, []);

    async function handleAdd(trackId: string) {
        setAdding(trackId);
        setError(null);
        try {
            await addTrackToPlaylist(playlistId, trackId);
            onAdded();
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Ошибка добавления');
        } finally {
            setAdding(null);
        }
    }

    return (
        <div className="modal-overlay" onClick={onClose}>
            <div className="modal" onClick={(e) => e.stopPropagation()}>
                <h2>Добавить треки в «{playlistName}»</h2>

                {loading && <p role="status">Загрузка…</p>}
                {error && <p className="modal-error" role="alert">{error}</p>}
                {!loading && tracks.length === 0 && (
                    <p>У вас пока нет треков в аудиотеке.</p>
                )}

                {!loading && tracks.length > 0 && (
                    <ul className="track-list-modal">
                        {tracks.map((track) => (
                            <li key={track.id} className="track-list-item">
                                <div className="track-list-item__info">
                                    <strong>{track.title}</strong>
                                    <span>{track.author}</span>
                                </div>
                                <button
                                    type="button"
                                    className="add-track-btn"
                                    onClick={() => handleAdd(track.id)}
                                    disabled={adding === track.id}
                                >
                                    {adding === track.id ? '…' : 'Добавить'}
                                </button>
                            </li>
                        ))}
                    </ul>
                )}

                <button type="button" className="modal-close-btn" onClick={onClose}>
                    Закрыть
                </button>
            </div>
        </div>
    );
}