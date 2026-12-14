import { useState, useRef } from 'react';
import { uploadPlaylistCover } from '../api/playlists';

interface Props {
    playlistId: string;
    onUploaded: () => void;
}

export function PlaylistCoverUpload({ playlistId, onUploaded }: Props) {
    const [uploading, setUploading] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const fileInputRef = useRef<HTMLInputElement>(null);

    async function handleFileChange(e: React.ChangeEvent<HTMLInputElement>) {
        const file = e.target.files?.[0];
        if (!file) return;

        setError(null);

        // Клиентская валидация (F_Playlist_12)
        const validTypes = ['image/jpeg', 'image/png'];
        if (!validTypes.includes(file.type)) {
            setError('Неподдерживаемый формат или размер изображения');
            if (fileInputRef.current) fileInputRef.current.value = '';
            return;
        }
        if (file.size > 10 * 1024 * 1024) {
            setError('Неподдерживаемый формат или размер изображения');
            if (fileInputRef.current) fileInputRef.current.value = '';
            return;
        }

        setUploading(true);
        try {
            await uploadPlaylistCover(playlistId, file);
            onUploaded();
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Ошибка загрузки');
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
                {uploading ? 'Загрузка…' : 'Обложка'}
            </button>
            {error && <p className="cover-upload-error">{error}</p>}
        </div>
    );
}