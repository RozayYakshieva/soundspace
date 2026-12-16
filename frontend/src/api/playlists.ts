import { request, ApiError, type Track } from '../api';

export interface Playlist {
    id: string;
    name: string;
    cover_available: boolean;
    created_at: string;
}

const BASE_URL = '/api/v1';

export async function getPlaylists(): Promise<Playlist[]> {
    const response = await request(`${BASE_URL}/playlists`, 200, { credentials: 'include' });
    return response.json();
}

export async function createPlaylist(name: string): Promise<Playlist> {
    const response = await request(`${BASE_URL}/playlists`, 201, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name }),
        credentials: 'include',
    });
    return response.json();
}

export async function deletePlaylist(playlistId: string): Promise<void> {
    await request(`${BASE_URL}/playlists/${playlistId}`, 204, {
        method: 'DELETE',
        credentials: 'include',
    });
}

export async function uploadPlaylistCover(playlistId: string, file: File): Promise<void> {
    const formData = new FormData();
    formData.append('image', file);

    let response: Response;
    try {
        response = await fetch(`${BASE_URL}/playlists/${playlistId}/cover`, {
            method: 'PUT',
            credentials: 'same-origin',
            body: formData,
        });
    } catch {
        throw new ApiError(0, { network: "Could not reach the server. Please try again." });
    }

    if (response.ok) return;

    const body = await response.json().catch(() => null);
    let extractedErrors: Record<string, string> = {};

    if (body && typeof body === "object") {
        if ("errors" in body && typeof body.errors === "object" && body.errors !== null) {
            extractedErrors = Object.fromEntries(
                Object.entries(body.errors).filter((entry): entry is [string, string] => typeof entry[1] === "string")
            );
        } else if ("message" in body && typeof body.message === "string") {
            extractedErrors = { image: body.message };
        } else if ("detail" in body && typeof body.detail === "string") {
            extractedErrors = { image: body.detail };
        }
    }

    if (Object.keys(extractedErrors).length === 0) {
        extractedErrors = { image: `Upload failed with status ${response.status}` };
    }

    throw new ApiError(response.status, extractedErrors);
}

export function getPlaylistCoverUrl(playlistId: string): string {
    return `${BASE_URL}/playlists/${playlistId}/cover`;
}

export async function getPlaylistTracks(playlistId: string): Promise<Track[]> {
    const response = await request(`${BASE_URL}/playlists/${playlistId}/tracks`, 200, { credentials: 'include' });
    return response.json();
}

export async function addTrackToPlaylist(playlistId: string, trackId: string): Promise<void> {
    // Expected status might be 200 or 201 depending on backend, request handles non-ok by throwing ApiError
    await request(`${BASE_URL}/playlists/${playlistId}/tracks`, 200, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ track_id: trackId }),
        credentials: 'include',
    });
}

export async function removeTrackFromPlaylist(playlistId: string, trackId: string): Promise<void> {
    await request(`${BASE_URL}/playlists/${playlistId}/tracks/${trackId}`, 204, {
        method: 'DELETE',
        credentials: 'include',
    });
}