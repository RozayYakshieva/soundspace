import { useCallback, useEffect, useMemo, useState } from "react";
import type { ReactNode } from "react";
import * as api from "./api";
import { AuthContext, SESSION_LIFETIME_MS } from "./auth-context";
import type { AuthView, Notice, SessionUser } from "./auth-context";

const STORAGE_KEY = "soundspace.session";

function readStoredUser(): SessionUser | null {
    try {
        const raw = localStorage.getItem(STORAGE_KEY);
        if (!raw) return null;
        const parsed = JSON.parse(raw) as Partial<SessionUser>;
        if (typeof parsed.email !== "string" || typeof parsed.issuedAt !== "number") return null;
        if (Date.now() - parsed.issuedAt >= SESSION_LIFETIME_MS) {
            localStorage.removeItem(STORAGE_KEY);
            return null;
        }
        return {
            email: parsed.email,
            name: typeof parsed.name === "string" ? parsed.name : null,
            issuedAt: parsed.issuedAt,
        };
    } catch {
        return null;
    }
}

function storeUser(user: SessionUser | null): void {
    try {
        if (user) localStorage.setItem(STORAGE_KEY, JSON.stringify(user));
        else localStorage.removeItem(STORAGE_KEY);
    } catch {
        // Storage unavailable — the session lives in memory only.
    }
}

export function AuthProvider({ children }: { children: ReactNode }) {
    const [user, setUser] = useState<SessionUser | null>(readStoredUser);
    const [authView, setAuthView] = useState<AuthView>("login");
    const [notice, setNotice] = useState<Notice | null>(null);
    const [prefillEmail, setPrefillEmail] = useState("");
    const [registeredName, setRegisteredName] = useState<{ email: string; name: string } | null>(null);

    const endSession = useCallback((nextNotice: Notice | null) => {
        storeUser(null);
        setUser(null);
        setAuthView("login");
        if (nextNotice) setNotice(nextNotice);
    }, []);

    useEffect(() => {
        api.setSessionExpiredHandler((message) => endSession({ kind: "danger", text: message }));
        return () => api.setSessionExpiredHandler(() => {});
    }, [endSession]);

    useEffect(() => {
        const onStorage = (event: StorageEvent) => {
            if (event.key === STORAGE_KEY && event.newValue === null) {
                setUser(null);
                setAuthView("login");
            }
        };
        window.addEventListener("storage", onStorage);
        return () => window.removeEventListener("storage", onStorage);
    }, []);

    const signIn = useCallback(
        async (email: string, password: string) => {
            await api.login(email, password);
            const known =
                registeredName && registeredName.email.toLowerCase() === email.toLowerCase()
                    ? registeredName.name
                    : null;
            const next: SessionUser = { email, name: known, issuedAt: Date.now() };
            storeUser(next);
            setUser(next);
            setNotice(null);
            setPrefillEmail("");
        },
        [registeredName],
    );

    const signUp = useCallback(async (email: string, name: string, password: string) => {
        await api.register(email, name, password);
        setRegisteredName({ email, name });
        setPrefillEmail(email);
        setAuthView("login");
        setNotice({ kind: "success", text: "Аккаунт создан! Войдите, чтобы открыть библиотеку." });
    }, []);

    // FIX for Comment 2: Show error message if logout fails (unless it's a 401, which means session is already dead).
    const signOut = useCallback(async () => {
        try {
            await api.logout();
            endSession({ kind: "info", text: "Вы вышли из аккаунта." });
        } catch (error) {
            if (error instanceof api.ApiError && error.status === 401) {
                endSession(null);
            } else {
                setNotice({ kind: "danger", text: "Выйти из аккаунта не удалось." });
            }
        }
    }, [endSession]);

    const value = useMemo(
        () => ({
            user,
            authView,
            notice,
            prefillEmail,
            showLogin: () => setAuthView("login"),
            showRegister: () => setAuthView("register"),
            dismissNotice: () => setNotice(null),
            signIn,
            signUp,
            signOut,
        }),
        [user, authView, notice, prefillEmail, signIn, signUp, signOut],
    );

    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}