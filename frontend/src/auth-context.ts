import { createContext, useContext } from "react";
export const SESSION_LIFETIME_MS = 7 * 24 * 60 * 60 * 1000;

export interface SessionUser {
    id: string;
    email: string;
    name: string;
    issuedAt: number;
    expiresAt: number;
    checkedAt: number;
    serverTime: number;
}

export type AuthView = "login" | "register";
export type NoticeKind = "success" | "info" | "danger";

export interface Notice {
    kind: NoticeKind;
    text: string;
}

export interface AuthContextValue {
    user: SessionUser | null;
    checkingSession: boolean;
    sessionError: string | null;
    authView: AuthView;
    notice: Notice | null;
    prefillEmail: string;
    retrySession: () => void;
    expireSession: () => void;
    showLogin: () => void;
    showRegister: () => void;
    dismissNotice: () => void;
    signIn: (email: string, password: string) => Promise<void>;
    signUp: (email: string, name: string, password: string) => Promise<void>;
    signOut: () => Promise<void>;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

export function useAuth(): AuthContextValue {
    const value = useContext(AuthContext);
    if (!value) throw new Error("useAuth must be used within AuthProvider");
    return value;
}
