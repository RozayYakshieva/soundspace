import { useEffect, useRef, useState } from "react";
import { updateTrackMetadata, ApiError, type Track } from "../api";
import { SpinnerIcon } from "../icons";

const MAX_LEN = 50;

interface EditTrackDialogProps {
    track: Track;
    onClose: () => void;
    onSaved: (updated: Track) => void;
}

export function EditTrackDialog({ track, onClose, onSaved }: EditTrackDialogProps) {
    const [genre, setGenre] = useState(track.genre ?? "");
    const [album, setAlbum] = useState(track.album_title ?? "");
    const [error, setError] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);
    const genreRef = useRef<HTMLInputElement>(null);

    useEffect(() => {
        genreRef.current?.focus();
        function onKeyDown(e: KeyboardEvent) {
            if (e.key === "Escape" && !submitting) onClose();
        }
        document.addEventListener("keydown", onKeyDown);
        return () => document.removeEventListener("keydown", onKeyDown);
    }, [submitting, onClose]);

    async function handleSubmit(e: React.FormEvent) {
        e.preventDefault();
        if (submitting) return;

        // Client-side guard mirrors the server's 50-char rule.
        if (genre.length > MAX_LEN || album.length > MAX_LEN) {
            setError(`Both fields must be ${MAX_LEN} characters or fewer.`);
            return; // do NOT touch the persisted value
        }

        setError(null);
        setSubmitting(true);
        try {
            const updated = await updateTrackMetadata(track.id, {
                genre: genre.trim(),
                album_title: album.trim(),
            });
            onSaved(updated);
        } catch (err) {
            // Server rejected (e.g. >50 chars): keep the persisted value displayed.
            const message = err instanceof ApiError
                ? (err.errors.genre || err.errors.album_title || err.message)
                : "Could not save the changes. Please try again.";
            setError(message);
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <div
            className="confirm-backdrop"
            onMouseDown={(e) => { if (e.target === e.currentTarget && !submitting) onClose(); }}
        >
            <div
                className="confirm-dialog edit-dialog"
                role="dialog"
                aria-modal="true"
                aria-labelledby="edit-title"
            >
                <h2 id="edit-title" className="confirm-dialog__title">Edit track details</h2>
                <p className="edit-dialog__subtitle">{track.title} · {track.author}</p>

                <form className="form" onSubmit={handleSubmit} noValidate>
                    <div className={`field${error && (genre.length > MAX_LEN || album.length > MAX_LEN) ? " field--error" : ""}`}>
                        <label className="field__label" htmlFor="edit-genre">Genre</label>
                        <div className="field__box">
                            <input
                                id="edit-genre"
                                ref={genreRef}
                                className="field__input"
                                value={genre}
                                onChange={(e) => setGenre(e.target.value)}
                                maxLength={MAX_LEN}
                                placeholder="e.g., Electronic"
                                disabled={submitting}
                            />
                        </div>
                        <span className="edit-dialog__count">{genre.length}/{MAX_LEN}</span>
                    </div>

                    <div className={`field${error && (genre.length > MAX_LEN || album.length > MAX_LEN) ? " field--error" : ""}`}>
                        <label className="field__label" htmlFor="edit-album">Album title</label>
                        <div className="field__box">
                            <input
                                id="edit-album"
                                className="field__input"
                                value={album}
                                onChange={(e) => setAlbum(e.target.value)}
                                maxLength={MAX_LEN}
                                placeholder="e.g., Midnight Sessions"
                                disabled={submitting}
                            />
                        </div>
                        <span className="edit-dialog__count">{album.length}/{MAX_LEN}</span>
                    </div>

                    {error && <p className="field__error" role="alert">{error}</p>}

                    <div className="confirm-dialog__actions">
                        <button type="button" className="btn btn--ghost" onClick={onClose} disabled={submitting}>
                            Cancel
                        </button>
                        <button type="submit" className="btn btn--primary" disabled={submitting} aria-busy={submitting}>
                            {submitting && <SpinnerIcon size={18} />}
                            {submitting ? "Saving…" : "Save changes"}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}