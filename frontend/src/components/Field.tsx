import { useId, useState } from "react";
import type { ReactNode } from "react";
import { EyeIcon, EyeOffIcon } from "../icons";

interface FieldProps {
    id: string;
    label: string;
    value: string;
    onChange: (value: string) => void;
    type?: "text" | "email" | "password";
    error?: string;
    hint?: ReactNode;
    autoComplete?: string;
    placeholder?: string;
    inputMode?: "email" | "text";
}

export function Field({
                          id,
                          label,
                          value,
                          onChange,
                          type = "text",
                          error,
                          hint,
                          autoComplete,
                          placeholder,
                          inputMode,
                      }: FieldProps) {
    const [revealed, setRevealed] = useState(false);
    const hintId = useId();
    const errorId = `${id}-error`;
    const isPassword = type === "password";
    const resolvedType = isPassword && revealed ? "text" : type;

    return (
        <div className={`field${error ? " field--error" : ""}`}>
            <label className="field__label" htmlFor={id}>
                {label}
            </label>
            <div className="field__box">
                <input
                    id={id}
                    className="field__input"
                    type={resolvedType}
                    value={value}
                    onChange={(event) => onChange(event.target.value)}
                    autoComplete={autoComplete}
                    placeholder={placeholder}
                    inputMode={inputMode}
                    aria-invalid={error ? true : undefined}
                    aria-describedby={error ? errorId : hint ? hintId : undefined}
                />
                {isPassword && (
                    <button
                        type="button"
                        className="field__reveal"
                        onClick={() => setRevealed((v) => !v)}
                        aria-label={revealed ? "Hide password" : "Show password"}
                        aria-pressed={revealed}
                    >
                        {revealed ? <EyeOffIcon size={18} /> : <EyeIcon size={18} />}
                    </button>
                )}
            </div>
            {error ? (
                <p className="field__error" id={errorId} role="alert">
                    {error}
                </p>
            ) : hint ? (
                <div className="field__hint" id={hintId}>
                    {hint}
                </div>
            ) : null}
        </div>
    );
}