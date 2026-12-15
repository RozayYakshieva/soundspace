import { usePlayer } from "../PlayerContext";
import { TrackCover } from "./TrackCover";
import { PauseIcon, PlayIcon, SkipBackIcon, SkipForwardIcon, VolumeIcon, VolumeMuteIcon } from "../icons";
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
        togglePlay, setVolume, seek, playNext, playPrev, hasNext, hasPrev
    } = usePlayer();

    if (!currentTrack) return null;

    const progressPercent = duration > 0 ? (currentTime / duration) * 100 : 0;

    return (
        <div className="player">
            <div className="player__controls">
                <div className="player__nav">
                    <button className="player__nav-btn" onClick={playPrev} disabled={!hasPrev} aria-label="Previous track" type="button">
                        <SkipBackIcon size={20} />
                    </button>
                    <button className="player__btn" onClick={togglePlay} aria-label={isPlaying ? "Pause" : "Play"} type="button">
                        {isPlaying ? <PauseIcon size={24} /> : <PlayIcon size={24} />}
                    </button>
                    <button className="player__nav-btn" onClick={playNext} disabled={!hasNext} aria-label="Next track" type="button">
                        <SkipForwardIcon size={20} />
                    </button>
                </div>

                <div className="player__info">
                    <TrackCover
                        trackId={currentTrack.id}
                        coverAvailable={currentTrack.cover_available}
                        className="player__cover"
                    />
                    <div className="player__meta">
                        <div className="player__title">{currentTrack.title}</div>
                        <div className="player__author">{currentTrack.author}</div>
                    </div>
                </div>

                <div className="player__progress">
                    <span className="player__time">{formatTime(currentTime)}</span>
                    <input
                        type="range" min={0} max={duration || 100} value={currentTime}
                        onChange={(e) => seek(Number(e.target.value))}
                        className="player__slider"
                        style={{ "--progress": `${progressPercent}%` } as React.CSSProperties}
                        aria-label="Track progress"
                    />
                    <span className="player__time">{formatTime(duration)}</span>
                </div>

                <div className="player__volume">
                    <button className="player__nav-btn" onClick={() => setVolume(volume === 0 ? 100 : 0)} aria-label={volume === 0 ? "Unmute" : "Mute"} type="button">
                        {volume === 0 ? <VolumeMuteIcon size={20} /> : <VolumeIcon size={20} />}
                    </button>
                    <input
                        type="range" min={0} max={100} value={volume}
                        onChange={(e) => setVolume(Number(e.target.value))}
                        className="player__slider player__slider--volume"
                        style={{ "--progress": `${volume}%` } as React.CSSProperties}
                        aria-label="Volume"
                    />
                </div>
            </div>
        </div>
    );
}