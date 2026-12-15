import { useEffect, useRef } from "react";
import { AlertIcon, SpinnerIcon } from "../icons";

interface ConfirmDialogProps {
    title: string;
    message: string;
    confirmLabel?: string;
    cancelLabel?: string;
    busy?: boolean;
    onConfirm: () => void;
    onCancel: () => void;
}

export function ConfirmDialog({
                                  title,
                                  message,
                                  confirmLabel = "Delete",
                                  cancelLabel = "Cancel",
                                  busy = false,
                                  onConfirm,
                                  onCancel,
                              }: ConfirmDialogProps) {
    const cancelRef = useRef<HTMLButtonElement>(null);

    useEffect(() => {
        cancelRef.current?.focus();
        function onKeyDown(e: KeyboardEvent) {
            if (e.key === "Escape" && !busy) onCancel();
        }
        document.addEventListener("keydown", onKeyDown);
        return () => document.removeEventListener("keydown", onKeyDown);
    }, [busy, onCancel]);

    return (
        <div
            className="confirm-backdrop"
            onMouseDown={(e) => { if (e.target === e.currentTarget && !busy) onCancel(); }}
        >
            <div
                className="confirm-dialog"
                role="alertdialog"
                aria-modal="true"
                aria-labelledby="confirm-title"
                aria-describedby="confirm-message"
            >
                <span className="confirm-dialog__icon" aria-hidden="true"><AlertIcon size={22} /></span>
                <h2 id="confirm-title" className="confirm-dialog__title">{title}</h2>
                <p id="confirm-message" className="confirm-dialog__text">{message}</p>
                <div className="confirm-dialog__actions">
                    <button ref={cancelRef} type="button" className="btn btn--ghost" onClick={onCancel} disabled={busy}>
                        {cancelLabel}
                    </button>
                    <button type="button" className="btn btn--danger" onClick={onConfirm} disabled={busy} aria-busy={busy}>
                        {busy && <SpinnerIcon size={18} />}
                        {busy ? "Deleting…" : confirmLabel}
                    </button>
                </div>
            </div>
        </div>
    );
}