import { useEffect, useRef } from "react";
import type { Track } from "../api";
import { PauseIcon, PlayIcon } from "../icons";

interface PlayerProps {
    track: Track;
    isPlaying: boolean;
    onTogglePlay: () => void;
}

export function Player({ track, isPlaying, onTogglePlay }: PlayerProps) {
    const audioRef = useRef<HTMLAudioElement>(null);

    // Automatically play/pause when the state changes or a new track is selected
    useEffect(() => {
        if (isPlaying) {
            audioRef.current?.play().catch((err) => console.error("Playback failed:", err));
        } else {
            audioRef.current?.pause();
        }
    }, [isPlaying, track.id]);

    const handleEnded = () => {
        onTogglePlay(); // Tells parent to set isPlaying to false
    };

    return (
        <div className="player">
            {/* key={track.id} forces React to recreate the audio element when the track changes */}
            <audio
                key={track.id}
                ref={audioRef}
                src={`/api/v1/tracks/${track.id}/stream`}
                onEnded={handleEnded}
            />
            <div className="player__controls">
                <button
                    className="player__btn"
                    onClick={onTogglePlay}
                    aria-label={isPlaying ? "Pause" : "Play"}
                    type="button"
                >
                    {isPlaying ? <PauseIcon size={24} /> : <PlayIcon size={24} />}
                </button>
                <div className="player__info">
                    <div className="player__title">{track.title}</div>
                    <div className="player__author">{track.author}</div>
                </div>
            </div>
        </div>
    );
}