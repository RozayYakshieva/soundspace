import { useState } from 'react';
import { createPlaylist, type Playlist } from '../api/playlists';

interface Props {
    onCreated: (playlist: Playlist) => void;
}

export function CreatePlaylistForm({ onCreated }: Props) {
    const [name, setName] = useState('');
    const [error, setError] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);

    async function handleSubmit(e: React.FormEvent) {
        e.preventDefault();
        setError(null);
        setSubmitting(true);
        try {
            const created = await createPlaylist(name.trim());
            onCreated(created);
            setName('');
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Неизвестная ошибка');
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <form className="create-playlist-form" onSubmit={handleSubmit}>
            <label htmlFor="playlist-name" className="form-label">
                Название плейлиста
            </label>
            <input
                id="playlist-name"
                className="form-input"
                type="text"
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="Например, Любимые треки"
                maxLength={100}
                disabled={submitting}
            />
            <p className="form-hint">Максимум 100 символов</p>

            {error && <p className="form-error" role="alert">{error}</p>}

            <button
                type="submit"
                className="form-button"
                disabled={submitting || name.trim().length === 0}
            >
                {submitting ? 'Создание…' : 'Создать плейлист'}
            </button>
        </form>
    );
}