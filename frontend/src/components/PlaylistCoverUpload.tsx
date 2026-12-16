import { forwardRef, useImperativeHandle, useRef, useState } from 'react';
import { uploadPlaylistCover } from '../api/playlists';
import { ApiError } from '../api';

export interface PlaylistCoverUploadHandle {
    open: () => void;
}

interface Props {
    playlistId: string;
    onUploaded: () => void;
    hideButton?: boolean;
}

const VALID_TYPES = ['image/jpeg', 'image/png'];
const MAX_SIZE = 10 * 1024 * 1024;

export const PlaylistCoverUpload = forwardRef<PlaylistCoverUploadHandle, Props>(
    function PlaylistCoverUpload({ playlistId, onUploaded, hideButton = false }, ref) {
        const [uploading, setUploading] = useState(false);
        const [error, setError] = useState<string | null>(null);
        const fileInputRef = useRef<HTMLInputElement>(null);

        useImperativeHandle(ref, () => ({
            open: () => fileInputRef.current?.click(),
        }));

        async function handleFileChange(e: React.ChangeEvent<HTMLInputElement>) {
            const file = e.target.files?.[0];
            if (!file) return;

            setError(null);

            if (!VALID_TYPES.includes(file.type) || file.size > MAX_SIZE) {
                setError('Unsupported image format or size');
                if (fileInputRef.current) fileInputRef.current.value = '';
                return;
            }

            setUploading(true);
            try {
                await uploadPlaylistCover(playlistId, file);
                onUploaded();
            } catch (err) {
                if (err instanceof ApiError) {
                    setError(err.errors.image || err.errors.general || err.message);
                } else {
                    setError(err instanceof Error ? err.message : 'Upload error');
                }
            } finally {
                setUploading(false);
                if (fileInputRef.current) fileInputRef.current.value = '';
            }
        }

        return (
            <div className="cover-upload">
                <input
                    ref={fileInputRef}
                    type="file"
                    accept="image/jpeg,image/png"
                    onChange={handleFileChange}
                    style={{ display: 'none' }}
                    disabled={uploading}
                />
                {!hideButton && (
                    <button
                        type="button"
                        className="cover-upload-btn"
                        onClick={() => fileInputRef.current?.click()}
                        disabled={uploading}
                    >
                        {uploading ? 'Uploading…' : 'Upload cover'}
                    </button>
                )}
                {error && <p className="cover-upload-error" style={{ color: 'var(--danger)', fontSize: '14px', marginTop: '8px' }}>{error}</p>}
            </div>
        );
    }
);