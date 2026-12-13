import { NoteIcon } from "../icons";
import type { Track } from "../api";

function formatDuration(seconds: number) {
    const rounded = Math.round(seconds);
    return `${Math.floor(rounded / 60)}:${String(rounded % 60).padStart(2, "0")}`;
}

export function TrackCard({ track }: { track: Track }) {
    return (
        <li className="track-card">
            <span className="track-card__icon" aria-hidden="true">
                <NoteIcon size={20} />
            </span>
            <div className="track-card__meta">
                <strong className="track-card__title">{track.title}</strong>
                <span className="track-card__author">
                    {track.author}{track.genre && ` · ${track.genre}`}
                </span>
            </div>
            <time className="track-card__duration" dateTime={`PT${track.duration_seconds}S`}>
                {formatDuration(track.duration_seconds)}
            </time>
            <span className="track-card__plays">{track.play_count} plays</span>
        </li>
    );
}