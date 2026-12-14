import { useEffect, useRef, useState } from "react";
import type { FormEvent } from "react";
import { ApiError } from "../api";
import type { FieldErrors } from "../api";
import { useAuth } from "../auth-context";
import { Field } from "../components/Field";
import { AlertIcon, SpinnerIcon } from "../icons";

// Exact FS wording required by issues #43/#45 — do not translate.
const EMAIL_INVALID = "Некорректный адрес электронной почты";
const PASSWORD_SHORT = "Пароль должен содержать не менее 8 символов";

export default function LoginPage() {
    const { signIn, showRegister, prefillEmail } = useAuth();
    const [values, setValues] = useState({ email: prefillEmail, password: "" });
    const [errors, setErrors] = useState<FieldErrors>({});
    const [formError, setFormError] = useState("");
    const [pending, setPending] = useState(false);
    const headingRef = useRef<HTMLHeadingElement>(null);

    useEffect(() => {
        headingRef.current?.focus();
    }, []);

    const set = (key: "email" | "password") => (value: string) => {
        setValues((v) => ({ ...v, [key]: value }));
        setFormError("");
        setErrors((e) => {
            if (!e[key]) return e;
            const next = { ...e };
            delete next[key];
            return next;
        });
    };

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        if (pending) return;
        setFormError("");

        const email = values.email.trim();
        const next: FieldErrors = {};
        if (!email || !email.includes("@")) next.email = EMAIL_INVALID;
        if (values.password.length === 0) next.password = PASSWORD_SHORT;
        if (Object.keys(next).length > 0) {
            setErrors(next);
            document.getElementById(`login-${Object.keys(next)[0]}`)?.focus();
            return;
        }

        setErrors({});
        setPending(true);
        try {
            await signIn(email, values.password);
        } catch (error) {
            if (error instanceof ApiError) {
                const fieldErrors: FieldErrors = {};
                let other = "";
                for (const [key, message] of Object.entries(error.errors)) {
                    if (key === "email" || key === "password") fieldErrors[key] = message;
                    else other ||= message;
                }
                setErrors(fieldErrors);
                setFormError(other || (Object.keys(fieldErrors).length > 0 ? "" : error.message));
            } else {
                setFormError("Something went wrong. Please try again.");
            }
            document.getElementById("login-password")?.focus();
        } finally {
            setPending(false);
        }
    }

    return (
        <>
            <h2 className="card__title" tabIndex={-1} ref={headingRef}>
                Welcome back
            </h2>
            <p className="card__sub">Sign in to open your library.</p>

            {formError && (
                <div className="form-alert" role="alert">
                    <AlertIcon size={18} />
                    <span>{formError}</span>
                </div>
            )}

            <form className="form" onSubmit={handleSubmit} noValidate>
                <Field
                    id="login-email"
                    label="Email"
                    type="email"
                    inputMode="email"
                    autoComplete="email"
                    placeholder="you@example.com"
                    value={values.email}
                    onChange={set("email")}
                    error={errors.email}
                />
                <Field
                    id="login-password"
                    label="Password"
                    type="password"
                    autoComplete="current-password"
                    placeholder="Your password"
                    value={values.password}
                    onChange={set("password")}
                    error={errors.password}
                />
                <button className="btn btn--primary" type="submit" disabled={pending} aria-busy={pending}>
                    {pending ? (
                        <>
                            <SpinnerIcon size={18} /> Signing in…
                        </>
                    ) : (
                        "Sign in"
                    )}
                </button>
            </form>

            <p className="card__switch">
                No account yet?{" "}
                <button type="button" className="link-btn" onClick={showRegister}>
                    Create one
                </button>
            </p>
        </>
    );
}