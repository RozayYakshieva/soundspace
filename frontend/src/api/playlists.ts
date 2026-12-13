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