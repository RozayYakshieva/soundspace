import { useEffect, useState } from 'react';
import { getPlaylists, type Playlist } from '../api/playlists';
import { PlaylistList } from '../components/PlaylistList';
import { CreatePlaylistForm } from '../components/CreatePlaylistForm';

export function PlaylistsPage() {
    const [playlists, setPlaylists] = useState<Playlist[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    async function load() {
        setLoading(true);
        setError(null);
        try {
            setPlaylists(await getPlaylists());
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Неизвестная ошибка');
        } finally {
            setLoading(false);
        }
    }

    useEffect(() => {
        load();
    }, []);

    function handleCreated(newPlaylist: Playlist) {
        setPlaylists((prev) => [newPlaylist, ...prev]);
    }

    if (loading) return <p className="status">Загрузка…</p>;
    if (error) {
        return (
            <div className="status status-error">
                <p>Ошибка: {error}</p>
                <button className="form-button" onClick={load}>
                    Попробовать снова
                </button>
            </div>
        );
    }

    return (
        <section className="playlists-page">
            <CreatePlaylistForm onCreated={handleCreated} />
            <PlaylistList playlists={playlists} onChanged={load} />
        </section>
    );
}