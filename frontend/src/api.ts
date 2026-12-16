import type { SessionUser } from "./auth-context";

export type FieldErrors = Record<string, string>;

export class ApiError extends Error {
    readonly status: number;
    readonly errors: FieldErrors;

    constructor(status: number, errors: FieldErrors) {
        super(Object.values(errors)[0] ?? `Unknown error (HTTP ${status})`);
        this.name = "ApiError";
        this.status = status;
        this.errors = errors;
    }
}

export const SIGN_IN_REQUIRED = "Sign-in required";
const NETWORK_ERROR = "Could not reach the server. Please try again.";
const INVALID_RESPONSE = "Unexpected response from the server. Please try again.";

function isObject(value: unknown): value is Record<string, unknown> {
    return typeof value === "object" && value !== null && !Array.isArray(value);
}

async function readJson(response: Response): Promise<unknown> {
    return response.json().catch(() => null);
}

function invalidResponse(response: Response) {
    return new ApiError(response.status, { response: INVALID_RESPONSE });
}

export async function request(path: string, expectedStatus: number, init: RequestInit = {}): Promise<Response> {
    let response: Response;
    try {
        response = await fetch(path, {
            ...init,
            credentials: "same-origin",
            cache: "no-store",
            redirect: "error",
        });
    } catch (error) {
        if (init.signal?.aborted) throw error;
        throw new ApiError(0, { network: NETWORK_ERROR });
    }

    if (response.status === expectedStatus) return response;
    if (response.ok) throw invalidResponse(response);

    const body = await readJson(response);

    // Robust error extraction
    let extractedErrors: FieldErrors = {};
    if (body && typeof body === "object") {
        if ("errors" in body && typeof body.errors === "object" && body.errors !== null) {
            extractedErrors = Object.fromEntries(
                Object.entries(body.errors).filter((entry): entry is [string, string] => typeof entry[1] === "string")
            );
        } else if ("message" in body && typeof body.message === "string") {
            extractedErrors = { general: body.message };
        } else if ("detail" in body && typeof body.detail === "string") {
            extractedErrors = { general: body.detail };
        } else if ("error" in body && typeof body.error === "string") {
            extractedErrors = { general: body.error };
        }
    }

    if (Object.keys(extractedErrors).length === 0) {
        extractedErrors = { general: `Request failed with status ${response.status}` };
    }

    throw new ApiError(response.status, extractedErrors);
}

function postJson(body: object): RequestInit {
    return { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) };
}

export async function register(email: string, name: string, password: string): Promise<void> {
    const response = await request("/api/v1/auth/register", 201, postJson({ email, name, password }));
    const body = await readJson(response);
    if (!isObject(body) || typeof body.id !== "string" || !body.id) throw invalidResponse(response);
}

export async function login(email: string, password: string): Promise<void> {
    const response = await request("/api/v1/auth/login", 200, postJson({ email, password }));
    if (await response.text() !== "") throw invalidResponse(response);
}

export async function logout(): Promise<void> {
    await request("/api/v1/auth/logout", 204, { method: "POST" });
}

export async function verifySession(signal?: AbortSignal): Promise<SessionUser> {
    const response = await request("/api/v1/auth/session", 200, { signal });
    const body = await readJson(response);
    if (!isObject(body)) throw invalidResponse(response);

    const { userId, email, name, issuedAt, expiresAt, serverTime } = body;
    if (typeof userId !== "string" || !userId || typeof email !== "string" || typeof name !== "string"
        || typeof issuedAt !== "number" || !Number.isSafeInteger(issuedAt)
        || typeof expiresAt !== "number" || !Number.isSafeInteger(expiresAt)
        || typeof serverTime !== "number" || !Number.isSafeInteger(serverTime)
        || issuedAt >= expiresAt || serverTime >= expiresAt) {
        throw invalidResponse(response);
    }

    return { id: userId, email, name, issuedAt, expiresAt, checkedAt: Date.now(), serverTime };
}

export interface Track {
    id: string;
    title: string;
    author: string;
    genre: string | null;
    album_title: string | null;
    duration_seconds: number;
    play_count: number;
    cover_available: boolean;
}

function isTrack(value: unknown): value is Track {
    return isObject(value) && typeof value.id === "string"
        && typeof value.title === "string" && typeof value.author === "string"
        && (value.genre === null || typeof value.genre === "string")
        && (value.album_title === null || typeof value.album_title === "string")
        && typeof value.duration_seconds === "number" && Number.isFinite(value.duration_seconds)
        && typeof value.play_count === "number" && Number.isSafeInteger(value.play_count)
        && typeof value.cover_available === "boolean";
}

export async function listTracks(signal: AbortSignal): Promise<Track[]> {
    const response = await request("/api/v1/tracks", 200, { signal });
    const body = await readJson(response);
    if (!Array.isArray(body) || !body.every(isTrack)) throw invalidResponse(response);
    return body;
}

export async function uploadTrack(file: File, title: string, author: string): Promise<void> {
    const formData = new FormData();
    formData.append("audio", file);
    formData.append("title", title);
    formData.append("author", author);

    let response: Response;
    try {
        response = await fetch("/api/v1/tracks", {
            method: "POST",
            credentials: "same-origin",
            body: formData,
        });
    } catch {
        throw new ApiError(0, { network: NETWORK_ERROR });
    }

    if (response.status === 204 || response.status === 201 || response.status === 200) {
        return;
    }

    const body: unknown = await response.json().catch(() => null);
    let extractedErrors: FieldErrors = {};

    if (body && typeof body === "object") {
        if ("errors" in body && typeof body.errors === "object" && body.errors !== null) {
            extractedErrors = Object.fromEntries(
                Object.entries(body.errors).filter((entry): entry is [string, string] => typeof entry[1] === "string")
            );
        } else if ("message" in body && typeof body.message === "string") {
            extractedErrors = { file: body.message };
        } else if ("detail" in body && typeof body.detail === "string") {
            extractedErrors = { file: body.detail };
        }
    }

    if (Object.keys(extractedErrors).length === 0) {
        extractedErrors = { file: `Upload failed with status ${response.status}` };
    }

    throw new ApiError(response.status, extractedErrors);
}

export function trackCoverUrl(trackId: string, version: number | string = 0): string {
    const base = `/api/v1/tracks/${trackId}/cover`;
    return version ? `${base}?v=${version}` : base;
}

export async function uploadTrackCover(trackId: string, file: File): Promise<Track> {
    const formData = new FormData();
    formData.append("image", file);

    let response: Response;
    try {
        response = await fetch(trackCoverUrl(trackId), {
            method: "PUT",
            credentials: "same-origin",
            body: formData,
        });
    } catch {
        throw new ApiError(0, { network: NETWORK_ERROR });
    }

    if (response.ok) {
        const body = await readJson(response);
        if (!isTrack(body)) throw invalidResponse(response);
        return body;
    }

    const body = await readJson(response);
    let extractedErrors: FieldErrors = {};
    if (body && typeof body === "object") {
        if ("errors" in body && typeof body.errors === "object" && body.errors !== null) {
            extractedErrors = Object.fromEntries(
                Object.entries(body.errors).filter((entry): entry is [string, string] => typeof entry[1] === "string")
            );
        } else if ("message" in body && typeof body.message === "string") {
            extractedErrors = { image: body.message };
        }
    }
    if (Object.keys(extractedErrors).length === 0) {
        extractedErrors = { image: `Upload failed with status ${response.status}` };
    }

    throw new ApiError(response.status, extractedErrors);
}

export async function deleteTrack(id: string): Promise<void> {
    await request(`/api/v1/tracks/${id}`, 204, { method: "DELETE" });
}

export async function updateTrackMetadata(
    id: string,
    fields: { genre?: string | null; album_title?: string | null },
): Promise<Track> {
    const response = await request(`/api/v1/tracks/${id}`, 200, {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(fields),
    });
    const body = await readJson(response);
    if (!isTrack(body)) throw invalidResponse(response);
    return body;
}

export async function reportPlay(
    trackId: string,
    payload: { playback_id: string; event: "ended" | "seek"; position_seconds?: number },
): Promise<number> {
    const response = await request(`/api/v1/tracks/${trackId}/plays`, 200, postJson(payload));
    const body = await readJson(response);
    if (!isObject(body) || typeof body.play_count !== "number" || !Number.isSafeInteger(body.play_count)) {
        throw invalidResponse(response);
    }
    return body.play_count;
}

export async function searchTracks(query: string, signal: AbortSignal): Promise<Track[]> {
    const response = await request(`/api/v1/search?q=${encodeURIComponent(query)}`, 200, { signal });
    const body = await readJson(response);
    if (!Array.isArray(body) || !body.every(isTrack)) throw invalidResponse(response);
    return body;
}