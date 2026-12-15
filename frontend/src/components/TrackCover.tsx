import { useState } from "react";
import { trackCoverUrl } from "../api";
import { NoteIcon } from "../icons";

interface TrackCoverProps {
    trackId: string;
    coverAvailable: boolean;
    /** bump after a successful upload to bypass browser image cache */
    version?: number | string;
    className?: string;
}

/** Saved cover or the standard placeholder (note icon). */
export function TrackCover({ trackId, coverAvailable, version = 0, className = "" }: TrackCoverProps) {
    const src = trackCoverUrl(trackId, version);
    const [failedSrc, setFailedSrc] = useState<string | null>(null);
    const showImage = coverAvailable && failedSrc !== src;

    return (
        <span className={`track-cover${className ? ` ${className}` : ""}`}>
            {showImage ? (
                <img
                    className="track-cover__img"
                    src={src}
                    alt="Track cover"
                    loading="lazy"
                    onError={() => setFailedSrc(src)}
                />
            ) : (
                <span className="track-cover__placeholder" aria-hidden="true">
                    <NoteIcon size={18} />
                </span>
            )}
        </span>
    );
}