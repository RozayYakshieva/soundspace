import { useEffect, useRef, useState } from "react";
import type { FormEvent } from "react";
import { ApiError } from "../api";
import type { FieldErrors } from "../api";
import { useAuth } from "../auth-context";
import { Field } from "../components/Field";
import { AlertIcon, SpinnerIcon } from "../icons";

// Exact FS wording required by issues #43/#45 — do not translate.
const EMAIL_INVALID = "Некорректный адрес электронной почты";
const NAME_REQUIRED = "Введите имя";
const PASSWORD_SHORT = "Пароль должен содержать не менее 8 символов";
const PASSWORD_LONG = "Пароль не должен превышать 20 символов";

function PasswordMeter({ password }: { password: string }) {
    const length = [...password].length;
    const zone = length === 0 ? "idle" : length < 8 ? "short" : length <= 20 ? "ok" : "long";
    const label =
        zone === "idle"
            ? "8–20 characters"
            : zone === "short"
                ? `${length}/8 — minimum`
                : zone === "ok"
                    ? `${length}/20 — looks good`
                    : `Too long: ${length}/20`;
    return (
        <div className={`meter meter--${zone}`}>
            <div className="meter__bars" aria-hidden="true">
                {Array.from({ length: 20 }, (_, i) => (
                    <span key={i} className={i < Math.min(length, 20) ? "on" : ""} />
                ))}
            </div>
            <span className="meter__label">{label}</span>
        </div>
    );
}

export default function RegisterPage() {
    const { signUp, showLogin } = useAuth();
    const [values, setValues] = useState({ email: "", name: "", password: "" });
    const [errors, setErrors] = useState<FieldErrors>({});
    const [formError, setFormError] = useState("");
    const [pending, setPending] = useState(false);
    const headingRef = useRef<HTMLHeadingElement>(null);

    useEffect(() => {
        headingRef.current?.focus();
    }, []);

    const set = (key: "email" | "name" | "password") => (value: string) => {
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
        const name = values.name.trim();
        const length = [...values.password].length;
        const next: FieldErrors = {};
        if (!email || !email.includes("@")) next.email = EMAIL_INVALID;
        if (!name) next.name = NAME_REQUIRED;
        if (length < 8) next.password = PASSWORD_SHORT;
        else if (length > 20) next.password = PASSWORD_LONG;
        if (Object.keys(next).length > 0) {
            setErrors(next);
            document.getElementById(`register-${Object.keys(next)[0]}`)?.focus();
            return;
        }

        setErrors({});
        setPending(true);
        try {
            await signUp(email, name, values.password);
        } catch (error) {
            if (error instanceof ApiError) {
                const fieldErrors: FieldErrors = {};
                let other = "";
                for (const [key, message] of Object.entries(error.errors)) {
                    if (key === "email" || key === "name" || key === "password") fieldErrors[key] = message;
                    else other ||= message;
                }
                setErrors(fieldErrors);
                setFormError(other || (Object.keys(fieldErrors).length > 0 ? "" : error.message));
            } else {
                setFormError("Something went wrong. Please try again.");
            }
        } finally {
            setPending(false);
        }
    }

    return (
        <>
            <h2 className="card__title" tabIndex={-1} ref={headingRef}>
                Create your account
            </h2>
            <p className="card__sub">Your personal music library — a minute away.</p>

            {formError && (
                <div className="form-alert" role="alert">
                    <AlertIcon size={18} />
                    <span>{formError}</span>
                </div>
            )}

            <form className="form" onSubmit={handleSubmit} noValidate>
                <Field
                    id="register-email"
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
                    id="register-name"
                    label="Name"
                    autoComplete="name"
                    placeholder="What should we call you?"
                    value={values.name}
                    onChange={set("name")}
                    error={errors.name}
                />
                <Field
                    id="register-password"
                    label="Password"
                    type="password"
                    autoComplete="new-password"
                    placeholder="8–20 characters"
                    value={values.password}
                    onChange={set("password")}
                    error={errors.password}
                    hint={<PasswordMeter password={values.password} />}
                />
                <button className="btn btn--primary" type="submit" disabled={pending} aria-busy={pending}>
                    {pending ? (
                        <>
                            <SpinnerIcon size={18} /> Creating account…
                        </>
                    ) : (
                        "Create account"
                    )}
                </button>
            </form>

            <p className="card__switch">
                Already have an account?{" "}
                <button type="button" className="link-btn" onClick={showLogin}>
                    Sign in
                </button>
            </p>
        </>
    );
}