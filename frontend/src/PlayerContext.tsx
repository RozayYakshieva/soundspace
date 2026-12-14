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

    // Queue management for Next/Prev across pages
    const [queue, setQueue] = useState<Track[]>([]);
    const [currentIndex, setCurrentIndex] = useState<number | null>(null);

    // Apply volume
    useEffect(() => {
        if (audioRef.current) audioRef.current.volume = volume / 100;
    }, [volume]);

    // Handle play/pause and track changes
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

    return (
        <PlayerContext.Provider value={{
            currentTrack, isPlaying, volume, currentTime, duration,
            playTrack, togglePlay: () => setIsPlaying(!isPlaying),
            setVolume: setVolumeState,
            seek: (time) => { if (audioRef.current) { audioRef.current.currentTime = time; setCurrentTime(time); } },
            playNext, playPrev,
            hasNext: currentIndex !== null && currentIndex < queue.length - 1,
            hasPrev: currentIndex !== null && currentIndex > 0
        }}>
            {/* The audio element lives at the root, so it NEVER unmounts when changing pages */}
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