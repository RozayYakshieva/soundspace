import type { CSSProperties } from "react";
import { usePlayer } from "../PlayerContext";
import {
    NoteIcon,
    PauseIcon,
    PlayIcon,
    SkipBackIcon,
    SkipForwardIcon,
    VolumeIcon,
    VolumeMuteIcon,
} from "../icons";
import "./Player.css";

function formatTime(seconds: number): string {
    if (!Number.isFinite(seconds)) return "0:00";
    const m = Math.floor(seconds / 60);
    const s = Math.floor(seconds % 60);
    return `${m}:${s.toString().padStart(2, "0")}`;
}

export function Player() {
    const {
        currentTrack, isPlaying, volume, currentTime, duration,
        togglePlay, setVolume, seek, playNext, playPrev, hasNext, hasPrev,
    } = usePlayer();

    if (!currentTrack) return null;

    const progress = duration > 0 ? (currentTime / duration) * 100 : 0;

    return (
        <footer className="player-bar" aria-label="Now playing">
            <div className="player-bar__inner">
                {/* now playing */}
                <div className="player-bar__track">
                    <div className="player-bar__cover" aria-hidden="true">
                        <NoteIcon size={22} />
                    </div>
                    <div className="player-bar__meta">
                        <div className="player-bar__title" title={currentTrack.title}>
                            {currentTrack.title}
                        </div>
                        <div className="player-bar__author" title={currentTrack.author}>
                            {currentTrack.author}
                        </div>
                    </div>
                </div>

                {/* transport + progress */}
                <div className="player-bar__center">
                    <div className="player-bar__buttons">
                        <button
                            type="button"
                            className="player-bar__nav-btn"
                            onClick={playPrev}
                            disabled={!hasPrev}
                            aria-label="Previous track"
                        >
                            <SkipBackIcon size={20} />
                        </button>
                        <button
                            type="button"
                            className="player-bar__play"
                            onClick={togglePlay}
                            aria-label={isPlaying ? "Pause" : "Play"}
                        >
                            {isPlaying ? <PauseIcon size={22} /> : <PlayIcon size={22} />}
                        </button>
                        <button
                            type="button"
                            className="player-bar__nav-btn"
                            onClick={playNext}
                            disabled={!hasNext}
                            aria-label="Next track"
                        >
                            <SkipForwardIcon size={20} />
                        </button>
                    </div>
                    <div className="player-bar__progress">
                        <span className="player-bar__time">{formatTime(currentTime)}</span>
                        <input
                            type="range"
                            className="player-bar__slider"
                            min={0}
                            max={duration || 100}
                            step="any"
                            value={Math.min(currentTime, duration || 100)}
                            onChange={(e) => seek(Number(e.target.value))}
                            style={{ "--progress": `${progress}%` } as CSSProperties}
                            aria-label="Seek"
                        />
                        <span className="player-bar__time">{formatTime(duration)}</span>
                    </div>
                </div>

                {/* volume */}
                <div className="player-bar__volume">
                    <button
                        type="button"
                        className="player-bar__nav-btn"
                        onClick={() => setVolume(volume > 0 ? 0 : 80)}
                        aria-label={volume === 0 ? "Unmute" : "Mute"}
                    >
                        {volume === 0 ? <VolumeMuteIcon size={18} /> : <VolumeIcon size={18} />}
                    </button>
                    <input
                        type="range"
                        className="player-bar__slider player-bar__slider--volume"
                        min={0}
                        max={100}
                        value={volume}
                        onChange={(e) => setVolume(Number(e.target.value))}
                        style={{ "--progress": `${volume}%` } as CSSProperties}
                        aria-label="Volume"
                    />
                </div>
            </div>
        </footer>
    );
}