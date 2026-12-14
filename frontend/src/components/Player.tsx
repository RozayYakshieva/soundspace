import { useEffect, useRef, useState } from "react";
import type { Track } from "../api";
import { PauseIcon, PlayIcon, SkipBackIcon, SkipForwardIcon, VolumeIcon, VolumeMuteIcon } from "../icons";

interface PlayerProps {
    track: Track;
    isPlaying: boolean;
    onTogglePlay: () => void;
    onNext: () => void;
    onPrev: () => void;
    hasNext: boolean;
    hasPrev: boolean;
}

function formatTime(seconds: number): string {
    if (!Number.isFinite(seconds)) return "0:00";
    const m = Math.floor(seconds / 60);
    const s = Math.floor(seconds % 60);
    return `${m}:${s.toString().padStart(2, "0")}`;
}

export function Player({ track, isPlaying, onTogglePlay, onNext, onPrev, hasNext, hasPrev }: PlayerProps) {
    const audioRef = useRef<HTMLAudioElement>(null);
    const [currentTime, setCurrentTime] = useState(0);
    const [duration, setDuration] = useState(0);
    // NEW: Volume state (0-100)
    const [volume, setVolume] = useState(100);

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

    // NEW: Apply volume to audio element whenever it changes
    useEffect(() => {
        if (audioRef.current) {
            audioRef.current.volume = volume / 100;
        }
    }, [volume]);

    const handleEnded = () => onNext();

    const handleTimeUpdate = () => {
        if (audioRef.current) setCurrentTime(audioRef.current.currentTime);
    };

    const handleLoadedMetadata = () => {
        if (audioRef.current) setDuration(audioRef.current.duration);
    };

    const handleSeek = (e: React.ChangeEvent<HTMLInputElement>) => {
        const time = Number(e.target.value);
        if (audioRef.current) {
            audioRef.current.currentTime = time;
            setCurrentTime(time);
        }
    };

    // NEW: Handle volume changes
    const handleVolumeChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        setVolume(Number(e.target.value));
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
                {/* Navigation Buttons */}
                <div className="player__nav">
                    <button className="player__nav-btn" onClick={onPrev} disabled={!hasPrev} aria-label="Previous track" type="button">
                        <SkipBackIcon size={20} />
                    </button>
                    <button className="player__btn" onClick={onTogglePlay} aria-label={isPlaying ? "Pause" : "Play"} type="button">
                        {isPlaying ? <PauseIcon size={24} /> : <PlayIcon size={24} />}
                    </button>
                    <button className="player__nav-btn" onClick={onNext} disabled={!hasNext} aria-label="Next track" type="button">
                        <SkipForwardIcon size={20} />
                    </button>
                </div>

                <div className="player__info">
                    <div className="player__title">{track.title}</div>
                    <div className="player__author">{track.author}</div>
                </div>

                {/* Seek Slider */}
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

                {/* NEW: Volume Control */}
                <div className="player__volume">
                    <button
                        className="player__nav-btn"
                        onClick={() => setVolume(volume === 0 ? 100 : 0)}
                        aria-label={volume === 0 ? "Unmute" : "Mute"}
                        type="button"
                    >
                        {volume === 0 ? <VolumeMuteIcon size={20} /> : <VolumeIcon size={20} />}
                    </button>
                    <input
                        type="range"
                        min={0}
                        max={100}
                        value={volume}
                        onChange={handleVolumeChange}
                        className="player__slider player__slider--volume"
                        style={{ "--progress": `${volume}%` } as React.CSSProperties}
                        aria-label="Volume"
                    />
                </div>
            </div>
        </div>
    );
}