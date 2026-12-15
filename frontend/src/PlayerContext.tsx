import { createContext, useContext, useRef, useState, useEffect, type ReactNode } from "react";
import type { Track } from "./api";

interface PlayerContextType {
    currentTrack: Track | null;
    isPlaying: boolean;
    volume: number;
    currentTime: number;
    duration: number;
    playTrack: (track: Track, trackList?: Track[]) => void;
    togglePlay: () => void;
    setVolume: (vol: number) => void;
    seek: (time: number) => void;
    playNext: () => void;
    playPrev: () => void;
    removeTrack: (trackId: string) => void;
    hasNext: boolean;
    hasPrev: boolean;
}

const PlayerContext = createContext<PlayerContextType | null>(null);

export function usePlayer() {
    const context = useContext(PlayerContext);
    if (!context) throw new Error("usePlayer must be used within a PlayerProvider");
    return context;
}

export function PlayerProvider({ children }: { children: ReactNode }) {
    const audioRef = useRef<HTMLAudioElement>(null);
    const [currentTrack, setCurrentTrack] = useState<Track | null>(null);
    const [isPlaying, setIsPlaying] = useState(false);
    const [volume, setVolumeState] = useState(100);
    const [currentTime, setCurrentTime] = useState(0);
    const [duration, setDuration] = useState(0);

    const [queue, setQueue] = useState<Track[]>([]);
    const [currentIndex, setCurrentIndex] = useState<number | null>(null);

    useEffect(() => {
        if (audioRef.current) audioRef.current.volume = volume / 100;
    }, [volume]);

    useEffect(() => {
        if (!audioRef.current) return;
        if (isPlaying) {
            audioRef.current.play().catch(() => setIsPlaying(false));
        } else {
            audioRef.current.pause();
        }
    }, [isPlaying, currentTrack]);

    const playTrack = (track: Track, trackList?: Track[]) => {
        if (trackList) {
            setQueue(trackList);
            const idx = trackList.findIndex(t => t.id === track.id);
            setCurrentIndex(idx !== -1 ? idx : 0);
        }

        if (currentTrack?.id === track.id) {
            setIsPlaying(!isPlaying);
        } else {
            setCurrentTrack(track);
            setIsPlaying(true);
            setCurrentTime(0);
        }
    };

    const playNext = () => {
        if (currentIndex === null || queue.length === 0) return;
        if (currentIndex < queue.length - 1) {
            setCurrentTrack(queue[currentIndex + 1]);
            setCurrentIndex(currentIndex + 1);
            setIsPlaying(true);
        } else {
            setIsPlaying(false);
        }
    };

    const playPrev = () => {
        if (currentIndex === null || queue.length === 0) return;
        if (currentIndex > 0) {
            setCurrentTrack(queue[currentIndex - 1]);
            setCurrentIndex(currentIndex - 1);
            setIsPlaying(true);
        } else {
            if (audioRef.current) audioRef.current.currentTime = 0;
            setIsPlaying(true);
        }
    };

    const removeTrack = (trackId: string) => {
        const idx = queue.findIndex(t => t.id === trackId);
        if (idx === -1 && currentTrack?.id !== trackId) return;

        const nextQueue = queue.filter(t => t.id !== trackId);
        setQueue(nextQueue);

        if (currentTrack?.id === trackId) {
            // The currently-playing track was deleted: stop playback and
            // advance the pointer without auto-playing the next one.
            const next = idx !== -1 && idx < nextQueue.length ? nextQueue[idx] : null;
            setCurrentTrack(next);
            setCurrentIndex(next ? idx : null);
            setIsPlaying(false);
            setCurrentTime(0);
            setDuration(0);
        } else if (idx !== -1 && currentIndex !== null && idx < currentIndex) {
            // A track earlier in the queue was removed — shift the pointer so
            // the currently-playing track keeps its index.
            setCurrentIndex(currentIndex - 1);
        }
    };

    return (
        <PlayerContext.Provider value={{
            currentTrack, isPlaying, volume, currentTime, duration,
            playTrack, togglePlay: () => setIsPlaying(!isPlaying),
            setVolume: setVolumeState,
            seek: (time) => { if (audioRef.current) { audioRef.current.currentTime = time; setCurrentTime(time); } },
            playNext, playPrev, removeTrack,
            hasNext: currentIndex !== null && currentIndex < queue.length - 1,
            hasPrev: currentIndex !== null && currentIndex > 0
        }}>
            {currentTrack && (
                <audio
                    key={currentTrack.id}
                    ref={audioRef}
                    src={`/api/v1/tracks/${currentTrack.id}/stream`}
                    onEnded={playNext}
                    onTimeUpdate={(e) => setCurrentTime(e.currentTarget.currentTime)}
                    onLoadedMetadata={(e) => setDuration(e.currentTarget.duration)}
                />
            )}
            {children}
        </PlayerContext.Provider>
    );
}