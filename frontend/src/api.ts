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

type SessionExpiredHandler = (message: string) => void;
let sessionExpiredHandler: SessionExpiredHandler = () => {};

export function setSessionExpiredHandler(handler: SessionExpiredHandler): void {
    sessionExpiredHandler = handler;
}

const PUBLIC_AUTH = /\/api\/v1\/auth\/(login|register)$/;
const NETWORK_ERROR = "Could not reach the server. Make sure Docker is running and try again.";

async function request<T>(path: string, init: RequestInit = {}): Promise<T | null> {
    let response: Response;
    try {
        response = await fetch(path, {
            credentials: "same-origin",
            ...init,
            headers: { "Content-Type": "application/json", ...init.headers },
        });
    } catch {
        throw new ApiError(0, { network: NETWORK_ERROR });
    }

    if (response.status === 204) return null;

    const body: unknown = await response.json().catch(() => null);

    if (!response.ok) {
        const errors = (body as { errors?: FieldErrors } | null)?.errors ?? {};
        if (response.status === 401 && !PUBLIC_AUTH.test(path)) {
            // Exact FS wording required by issue #44 — do not translate.
            sessionExpiredHandler(errors.auth ?? "Требуется вход в систему");
        }
        throw new ApiError(response.status, errors);
    }
    return body as T | null;
}

export interface RegisteredUser {
    id: string;
}

export function register(email: string, name: string, password: string): Promise<RegisteredUser | null> {
    return request<RegisteredUser>("/api/v1/auth/register", {
        method: "POST",
        body: JSON.stringify({ email, name, password }),
    });
}

export function login(email: string, password: string): Promise<null> {
    return request<null>("/api/v1/auth/login", {
        method: "POST",
        body: JSON.stringify({ email, password }),
    });
}

export function logout(): Promise<null> {
    return request<null>("/api/v1/auth/logout", { method: "POST" });
}

export function verifySession(): Promise<null> {
    return request<null>("/api/v1/auth/session");
}