import { useState } from 'react';
import { createPlaylist, type Playlist } from '../api/playlists';

interface Props {
    onCreated: (playlist: Playlist) => void;
    onCancel?: () => void;
}

export function CreatePlaylistForm({ onCreated, onCancel }: Props) {
    const [name, setName] = useState('');
    const [error, setError] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);

    const trimmed = name.trim();
    const isValid = trimmed.length > 0 && trimmed.length <= 100;

    async function handleSubmit(e: React.FormEvent) {
        e.preventDefault();
        if (!isValid || submitting) return;

        setError(null);
        setSubmitting(true);
        try {
            const created = await createPlaylist(trimmed);
            onCreated(created);
            setName('');
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Unknown error');
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <form className="create-playlist-form" onSubmit={handleSubmit}>
            <label htmlFor="playlist-name">Playlist name</label>
            <input
                id="playlist-name"
                type="text"
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="e.g., Favorite tracks"
                maxLength={100}
                disabled={submitting}
            />
            <p className="form-hint">Maximum 100 characters</p>
            {error && <p className="form-error">{error}</p>}
            <div className="form-actions">
                <button
                    type="submit"
                    className="form-button"
                    disabled={!isValid || submitting}
                >
                    {submitting ? 'Creating…' : 'Create playlist'}
                </button>
                {onCancel && (
                    <button
                        type="button"
                        className="form-button form-button--ghost"
                        onClick={onCancel}
                        disabled={submitting}
                    >
                        Cancel
                    </button>
                )}
            </div>
        </form>
    );
}