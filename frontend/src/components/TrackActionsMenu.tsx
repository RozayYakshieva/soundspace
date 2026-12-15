import { useEffect, useRef, useState } from "react";
import { EditIcon, MoreIcon, SpinnerIcon, TrashIcon, UploadIcon } from "../icons";

interface TrackActionsMenuProps {
    trackTitle: string;
    onEdit: () => void;
    onUploadCover: () => void;
    onDelete: () => void;
    uploadDisabled?: boolean;
}

export function TrackActionsMenu({ trackTitle, onEdit, onUploadCover, onDelete, uploadDisabled = false }: TrackActionsMenuProps) {
    const [open, setOpen] = useState(false);
    const rootRef = useRef<HTMLDivElement>(null);

    useEffect(() => {
        if (!open) return;
        function onPointerDown(e: PointerEvent) {
            if (rootRef.current && !rootRef.current.contains(e.target as Node)) setOpen(false);
        }
        function onKeyDown(e: KeyboardEvent) {
            if (e.key === "Escape") setOpen(false);
        }
        document.addEventListener("pointerdown", onPointerDown);
        document.addEventListener("keydown", onKeyDown);
        return () => {
            document.removeEventListener("pointerdown", onPointerDown);
            document.removeEventListener("keydown", onKeyDown);
        };
    }, [open]);

    return (
        <div className="track-menu" ref={rootRef}>
            <button
                type="button"
                className="track-menu__trigger"
                aria-label={`Actions for ${trackTitle}`}
                aria-haspopup="menu"
                aria-expanded={open}
                onClick={() => setOpen((v) => !v)}
            >
                <MoreIcon size={18} />
            </button>

            {open && (
                <div className="track-menu__panel" role="menu">
                    <button
                        type="button"
                        role="menuitem"
                        className="track-menu__item"
                        onClick={() => { setOpen(false); onEdit(); }}
                    >
                        <EditIcon size={16} /> Edit details
                    </button>
                    <button
                        type="button"
                        role="menuitem"
                        className="track-menu__item"
                        disabled={uploadDisabled}
                        onClick={() => { setOpen(false); onUploadCover(); }}
                    >
                        {uploadDisabled ? <SpinnerIcon size={16} /> : <UploadIcon size={16} />}
                        {uploadDisabled ? "Uploading…" : "Upload cover"}
                    </button>
                    <button
                        type="button"
                        role="menuitem"
                        className="track-menu__item track-menu__item--danger"
                        onClick={() => { setOpen(false); onDelete(); }}
                    >
                        <TrashIcon size={16} /> Delete track
                    </button>
                </div>
            )}
        </div>
    );
}