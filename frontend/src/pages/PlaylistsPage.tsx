import { useEffect, useState } from 'react';
import { getPlaylists, type Playlist } from '../api/playlists';
import { PlaylistList } from '../components/PlaylistList';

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
            setError(err instanceof Error ? err.message : 'Unknown error');
        } finally {
            setLoading(false);
        }
    }

    useEffect(() => {
        load();
    }, []);

    if (loading) return <p className="status">Loading…</p>;
    if (error) {
        return (
            <div className="status status-error">
                <p>Error: {error}</p>
                <button className="form-button" onClick={load}>
                    Try again
                </button>
            </div>
        );
    }

    return (
        <section className="playlists-page">
            <PlaylistList playlists={playlists} onChanged={load} />
        </section>
    );
}