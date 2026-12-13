import { createContext, useContext } from "react";

export interface SessionUser {
    email: string;
    name: string | null;
    issuedAt: number;
}

export type AuthView = "login" | "register";
export type NoticeKind = "success" | "info" | "danger";

export interface Notice {
    kind: NoticeKind;
    text: string;
}

export interface AuthContextValue {
    user: SessionUser | null;
    authView: AuthView;
    notice: Notice | null;
    prefillEmail: string;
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

export const SESSION_LIFETIME_MS = 7 * 24 * 60 * 60 * 1000;