import type { Track } from './tracks';
export interface Playlist {
    id: string;
    name: string;
    cover_available: boolean;
    created_at: string;
}

const BASE_URL = '/api/v1';

export async function getPlaylists(): Promise<Playlist[]> {
    const response = await fetch(`${BASE_URL}/playlists`, {
        credentials: 'include',
    });
    if (!response.ok) {
        throw new Error(`Не удалось загрузить плейлисты (${response.status})`);
    }
    return response.json();
}

export async function createPlaylist(name: string): Promise<Playlist> {
    const response = await fetch(`${BASE_URL}/playlists`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name }),
        credentials: 'include',   // ← и вот это
    });

    if (response.status === 422) {
        const body = await response.json().catch(() => null);
        const msg =
            (typeof body?.name === 'string' && body.name) ||
            (typeof body?.message === 'string' && body.message) ||
            'Некорректное название плейлиста';
        throw new Error(msg);
    }

    if (!response.ok) {
        throw new Error(`Не удалось создать плейлист (${response.status})`);
    }
    return response.json();
}

// Обложки плейлистов
export async function uploadPlaylistCover(playlistId: string, file: File): Promise<void> {
    const formData = new FormData();
    formData.append('image', file);

    const response = await fetch(`${BASE_URL}/playlists/${playlistId}/cover`, {
        method: 'PUT',
        body: formData,
        credentials: 'include',
    });

    if (!response.ok) {
        const body = await response.json().catch(() => null);
        const msg =
            (typeof body?.image === 'string' && body.image) ||
            (typeof body?.message === 'string' && body.message) ||
            'Неподдерживаемый формат или размер изображения';
        throw new Error(msg);
    }
}

export function getPlaylistCoverUrl(playlistId: string): string {
    return `${BASE_URL}/playlists/${playlistId}/cover`;
}

//Треки в плейлисте

export async function getPlaylistTracks(playlistId: string): Promise<Track[]> {
    const response = await fetch(`${BASE_URL}/playlists/${playlistId}/tracks`, {
        credentials: 'include',
    });
    if (!response.ok) {
        throw new Error(`Не удалось загрузить треки плейлиста (${response.status})`);
    }
    return response.json();
}

export async function addTrackToPlaylist(playlistId: string, trackId: string): Promise<void> {
    const response = await fetch(`${BASE_URL}/playlists/${playlistId}/tracks`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ track_id: trackId }),
        credentials: 'include',
    });

    if (response.status === 409) {
        const body = await response.json().catch(() => null);
        const msg =
            (typeof body?.message === 'string' && body.message) ||
            'Трек уже добавлен';
        throw new Error(msg);
    }

    if (!response.ok) {
        throw new Error(`Не удалось добавить трек (${response.status})`);
    }
}

export async function removeTrackFromPlaylist(playlistId: string, trackId: string): Promise<void> {
    const response = await fetch(`${BASE_URL}/playlists/${playlistId}/tracks/${trackId}`, {
        method: 'DELETE',
        credentials: 'include',
    });
    if (!response.ok) {
        throw new Error(`Не удалось удалить трек (${response.status})`);
    }
}