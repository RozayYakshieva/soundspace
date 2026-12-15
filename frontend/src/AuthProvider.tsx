import { useCallback, useEffect, useRef, useState } from "react";
import type { ReactNode } from "react";
import * as api from "./api";
import { AuthContext } from "./auth-context";
import type { AuthView, Notice, SessionUser } from "./auth-context";

const AUTH_CHANNEL = "soundspace.auth";
const SESSION_ERROR = "Could not verify your session. Please try again.";

export function AuthProvider({ children }: { children: ReactNode }) {
    const [user, setUser] = useState<SessionUser | null>(null);
    const [checkingSession, setCheckingSession] = useState(true);
    const [sessionError, setSessionError] = useState<string | null>(null);
    const [authView, setAuthView] = useState<AuthView>("login");
    const [notice, setNotice] = useState<Notice | null>(null);
    const [prefillEmail, setPrefillEmail] = useState("");
    const currentUser = useRef<SessionUser | null>(null);
    const sessionRequest = useRef<AbortController | null>(null);
    const mutationInProgress = useRef(false);
    const recheckAfterMutation = useRef(false);
    const authChannel = useRef<BroadcastChannel | null>(null);

    const updateUser = useCallback((next: SessionUser | null) => {
        currentUser.current = next;
        setUser(next);
    }, []);

    const endSession = useCallback((nextNotice: Notice) => {
        updateUser(null);
        setAuthView("login");
        setNotice(nextNotice);
    }, [updateUser]);

    const expireSession = useCallback(() => {
        sessionRequest.current?.abort();
        setCheckingSession(false);
        endSession({ kind: "danger", text: api.SIGN_IN_REQUIRED });
    }, [endSession]);

    const refreshSession = useCallback(async (blockUi: boolean) => {
        if (mutationInProgress.current) {
            recheckAfterMutation.current = true;
            return;
        }

        sessionRequest.current?.abort();
        const controller = new AbortController();
        sessionRequest.current = controller;
        if (blockUi) setCheckingSession(true);
        setSessionError(null);

        try {
            const session = await api.verifySession(controller.signal);
            if (!controller.signal.aborted) {
                if (session.id !== currentUser.current?.id) setNotice(null);
                updateUser(session);
            }
        } catch (error) {
            if (controller.signal.aborted) return;
            if (error instanceof api.ApiError && error.status === 401) {
                if (currentUser.current) endSession({ kind: "danger", text: api.SIGN_IN_REQUIRED });
            } else {
                updateUser(null);
                setSessionError(SESSION_ERROR);
            }
        } finally {
            if (!controller.signal.aborted) {
                sessionRequest.current = null;
                setCheckingSession(false);
            }
        }
    }, [endSession, updateUser]);

    useEffect(() => {
        // Remove the profile previously cached by older builds. The cookie remains server-managed.
        try {
            localStorage.removeItem("soundspace.session");
        } catch {
            // Storage can be disabled by the browser.
        }

        const channel = typeof BroadcastChannel === "undefined" ? null : new BroadcastChannel(AUTH_CHANNEL);
        authChannel.current = channel;
        const onAuthChange = () => { void refreshSession(true); };
        const onFocus = () => { void refreshSession(false); };
        channel?.addEventListener("message", onAuthChange);
        window.addEventListener("focus", onFocus);
        const initialCheck = window.setTimeout(onAuthChange, 0);

        return () => {
            window.clearTimeout(initialCheck);
            sessionRequest.current?.abort();
            window.removeEventListener("focus", onFocus);
            channel?.close();
            authChannel.current = null;
        };
    }, [refreshSession]);

    useEffect(() => {
        if (!user) return;
        const delay = Math.max(0, user.expiresAt - user.serverTime - (Date.now() - user.checkedAt));
        const timer = window.setTimeout(() => { void refreshSession(true); }, delay);
        return () => window.clearTimeout(timer);
    }, [user, refreshSession]);

    function finishMutation() {
        mutationInProgress.current = false;
        if (recheckAfterMutation.current) {
            recheckAfterMutation.current = false;
            void refreshSession(true);
        }
    }

    async function signIn(email: string, password: string) {
        mutationInProgress.current = true;
        sessionRequest.current?.abort();

        try {
            await api.login(email, password);
            authChannel.current?.postMessage(null);
            const session = await api.verifySession();
            updateUser(session);
            setNotice(null);
            setPrefillEmail("");
        } finally {
            finishMutation();
        }
    }

    async function signUp(email: string, name: string, password: string) {
        await api.register(email, name, password);
        setPrefillEmail(email);
        setAuthView("login");
        setNotice({ kind: "success", text: "Account created! Sign in to open your library." });
    }

    async function signOut() {
        mutationInProgress.current = true;
        sessionRequest.current?.abort();

        try {
            await api.logout();
            endSession({ kind: "info", text: "You have signed out." });
            authChannel.current?.postMessage(null);
        } catch (error) {
            if (error instanceof api.ApiError && error.status === 401) {
                endSession({ kind: "danger", text: api.SIGN_IN_REQUIRED });
                authChannel.current?.postMessage(null);
            } else {
                setNotice({ kind: "danger", text: "Could not sign out. Please try again." });
            }
        } finally {
            finishMutation();
        }
    }

    return (
        <AuthContext.Provider value={{
            user,
            checkingSession,
            sessionError,
            authView,
            notice,
            prefillEmail,
            retrySession: () => { void refreshSession(true); },
            expireSession,
            showLogin: () => setAuthView("login"),
            showRegister: () => setAuthView("register"),
            dismissNotice: () => setNotice(null),
            signIn,
            signUp,
            signOut,
        }}>
            {children}
        </AuthContext.Provider>
    );
}
