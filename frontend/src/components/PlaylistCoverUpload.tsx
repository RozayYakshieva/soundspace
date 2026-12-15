import { useState, useRef } from 'react';
import { uploadPlaylistCover } from '../api/playlists';

interface Props {
    playlistId: string;
    onUploaded: () => void;
}

const VALID_TYPES = ['image/jpeg', 'image/png'];
const MAX_SIZE = 10 * 1024 * 1024;

export function PlaylistCoverUpload({ playlistId, onUploaded }: Props) {
    const [uploading, setUploading] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const fileInputRef = useRef<HTMLInputElement>(null);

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
            setError(err instanceof Error ? err.message : 'Upload error');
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
            <button
                type="button"
                className="cover-upload-btn"
                onClick={() => fileInputRef.current?.click()}
                disabled={uploading}
            >
                {uploading ? 'Uploading…' : 'Upload cover'}
            </button>
            {error && <p className="cover-upload-error">{error}</p>}
        </div>
    );
}