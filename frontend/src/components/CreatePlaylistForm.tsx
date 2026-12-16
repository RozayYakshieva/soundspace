import { useEffect, useRef, useState } from 'react';
import { createPlaylist, uploadPlaylistCover, type Playlist } from '../api/playlists';

interface Props {
    onCreated: (playlist: Playlist) => void;
    onCancel?: () => void;
}

const VALID_TYPES = ['image/jpeg', 'image/png'];
const MAX_SIZE = 10 * 1024 * 1024;

export function CreatePlaylistForm({ onCreated, onCancel }: Props) {
    const [name, setName] = useState('');
    const [coverFile, setCoverFile] = useState<File | null>(null);
    const [coverPreview, setCoverPreview] = useState<string | null>(null);
    const [createdPlaylist, setCreatedPlaylist] = useState<Playlist | null>(null);
    const [error, setError] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);
    const [touched, setTouched] = useState(false);
    const [submitted, setSubmitted] = useState(false);
    const fileInputRef = useRef<HTMLInputElement>(null);

    const trimmed = name.trim();
    let nameError: string | null = null;
    if (trimmed.length === 0) {
        nameError = 'Playlist name is required';
    } else if (trimmed.length > 100) {
        nameError = 'Maximum length is 100 characters';
    }
    const isValid = nameError === null;

    useEffect(() => {
        if (!coverFile) {
            setCoverPreview(null);
            return;
        }
        const url = URL.createObjectURL(coverFile);
        setCoverPreview(url);
        return () => URL.revokeObjectURL(url);
    }, [coverFile]);

    function handleCoverChange(e: React.ChangeEvent<HTMLInputElement>) {
        const file = e.target.files?.[0];
        if (!file) return;

        setError(null);

        if (!VALID_TYPES.includes(file.type) || file.size > MAX_SIZE) {
            setError('Unsupported image format or size');
            if (fileInputRef.current) fileInputRef.current.value = '';
            return;
        }

        setCoverFile(file);
    }

    function handleRemoveCover() {
        setCoverFile(null);
        if (fileInputRef.current) fileInputRef.current.value = '';
    }

    async function handleSubmit(e: React.FormEvent) {
        e.preventDefault();
        setSubmitted(true);
        setTouched(true);
        if (!isValid || submitting) return;

        setError(null);
        setSubmitting(true);
        try {
            let playlist = createdPlaylist;

            if (!playlist) {
                playlist = await createPlaylist(trimmed);
                setCreatedPlaylist(playlist);
            }

            if (coverFile) {
                await uploadPlaylistCover(playlist.id, coverFile);
            }

            onCreated(playlist);
            setName('');
            setCoverFile(null);
            setCreatedPlaylist(null);
            if (fileInputRef.current) fileInputRef.current.value = '';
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
                onBlur={() => setTouched(true)}
                placeholder="e.g., Favorite tracks"
                disabled={submitting}
                aria-invalid={Boolean(nameError && (touched || submitted))}
            />
            {trimmed.length > 100 && (
                <p className="field__error">Maximum length is 100 characters</p>
            )}
            {(touched || submitted) && trimmed.length === 0 && (
                <p className="field__error">Playlist name is required</p>
            )}
            <p className="form-hint">Maximum 100 characters</p>

            <div className="create-playlist-cover">
                <span className="create-playlist-cover__label">Playlist cover (optional)</span>
                <input
                    ref={fileInputRef}
                    type="file"
                    accept="image/jpeg,image/png"
                    onChange={handleCoverChange}
                    style={{ display: 'none' }}
                    disabled={submitting}
                />
                <div className="create-playlist-cover__row">
                    {coverPreview && (
                        <img
                            src={coverPreview}
                            alt="Playlist cover preview"
                            className="create-playlist-cover__preview"
                        />
                    )}
                    <div className="create-playlist-cover__controls">
                        <button
                            type="button"
                            className="cover-upload-btn"
                            onClick={() => fileInputRef.current?.click()}
                            disabled={submitting}
                        >
                            {coverFile ? 'Change cover' : 'Choose cover'}
                        </button>
                        {coverFile && (
                            <button
                                type="button"
                                className="cover-remove-btn"
                                onClick={handleRemoveCover}
                                disabled={submitting}
                            >
                                Remove
                            </button>
                        )}
                    </div>
                </div>
            </div>

            {error && <p className="form-error">{error}</p>}
            <div className="form-actions">
                <button
                    type="submit"
                    className="form-button"
                    disabled={submitting}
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