import type { Notice } from "../auth-context";
import { AlertIcon, CheckIcon, CloseIcon, InfoIcon } from "../icons";

interface NoticeBannerProps {
    notice: Notice;
    onDismiss: () => void;
}

export function NoticeBanner({ notice, onDismiss }: NoticeBannerProps) {
    const Icon = notice.kind === "success" ? CheckIcon : notice.kind === "danger" ? AlertIcon : InfoIcon;
    return (
        <div className={`notice notice--${notice.kind}`} role={notice.kind === "danger" ? "alert" : "status"}>
            <Icon size={18} />
            <p>{notice.text}</p>
            <button type="button" className="notice__close" onClick={onDismiss} aria-label="Dismiss message">
                <CloseIcon size={16} />
            </button>
        </div>
    );
}