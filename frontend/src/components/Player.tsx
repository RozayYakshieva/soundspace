import { useEffect, useRef, useState } from "react";
import type { Track } from "../api";
import { PauseIcon, PlayIcon } from "../icons";

interface PlayerProps {
    track: Track;
    isPlaying: boolean;
    onTogglePlay: () => void;
}

function formatTime(seconds: number): string {
    if (!Number.isFinite(seconds)) return "0:00";
    const m = Math.floor(seconds / 60);
    const s = Math.floor(seconds % 60);
    return `${m}:${s.toString().padStart(2, "0")}`;
}

export function Player({ track, isPlaying, onTogglePlay }: PlayerProps) {
    const audioRef = useRef<HTMLAudioElement>(null);
    const [currentTime, setCurrentTime] = useState(0);
    const [duration, setDuration] = useState(0);

    // Auto play/pause when state or track changes
    useEffect(() => {
        if (isPlaying) {
            audioRef.current?.play().catch((err) => console.error("Playback failed:", err));
        } else {
            audioRef.current?.pause();
        }
    }, [isPlaying, track.id]);

    // Reset time state when a new track is loaded
    useEffect(() => {
        setCurrentTime(0);
        setDuration(0);
    }, [track.id]);

    const handleEnded = () => {
        onTogglePlay();
    };

    const handleTimeUpdate = () => {
        if (audioRef.current) {
            setCurrentTime(audioRef.current.currentTime);
        }
    };

    const handleLoadedMetadata = () => {
        if (audioRef.current) {
            setDuration(audioRef.current.duration);
        }
    };

    const handleSeek = (e: React.ChangeEvent<HTMLInputElement>) => {
        const time = Number(e.target.value);
        if (audioRef.current) {
            audioRef.current.currentTime = time;
            setCurrentTime(time);
        }
    };

    const progressPercent = duration > 0 ? (currentTime / duration) * 100 : 0;

    return (
        <div className="player">
            <audio
                key={track.id}
                ref={audioRef}
                src={`/api/v1/tracks/${track.id}/stream`}
                onEnded={handleEnded}
                onTimeUpdate={handleTimeUpdate}
                onLoadedMetadata={handleLoadedMetadata}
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

                <div className="player__progress">
                    <span className="player__time">{formatTime(currentTime)}</span>
                    <input
                        type="range"
                        min={0}
                        max={duration || 100}
                        value={currentTime}
                        onChange={handleSeek}
                        className="player__slider"
                        style={{ "--progress": `${progressPercent}%` } as React.CSSProperties}
                        aria-label="Track progress"
                    />
                    <span className="player__time">{formatTime(duration)}</span>
                </div>
            </div>
        </div>
    );
}