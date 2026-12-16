import { createContext, useContext, useRef, useState, useEffect, type ReactNode } from "react";
import { reportPlay, type Track } from "./api";

interface PlayerContextType {
    currentTrack: Track | null;
    isPlaying: boolean;
    volume: number;
    currentTime: number;
    duration: number;
    playCountOverrides: Record<string, number>;
    playTrack: (track: Track, trackList?: Track[], playlistId?: string) => void;
    togglePlay: () => void;
    setVolume: (vol: number) => void;
    seek: (time: number) => void;
    playNext: () => void;
    playPrev: () => void;
    removeTrack: (trackId: string) => void;
    hasNext: boolean;
    hasPrev: boolean;
    currentPlaylistId: string | null;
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
    const [currentPlaylistId, setCurrentPlaylistId] = useState<string | null>(null);

    // Latest server play_count per track, so the library rows update live (F_Library_18).
    const [playCountOverrides, setPlayCountOverrides] = useState<Record<string, number>>({});

    // One playback_id per playback session; reused across pause/resume/retries/seek.
    const playbackIdRef = useRef<string>("");

    useEffect(() => {
        if (audioRef.current) audioRef.current.volume = volume / 100;
    }, [volume, currentTrack]);

    useEffect(() => {
        if (!audioRef.current) return;
        if (isPlaying) {
            audioRef.current.play().catch(() => setIsPlaying(false));
        } else {
            audioRef.current.pause();
        }
    }, [isPlaying, currentTrack]);

    function applyCount(trackId: string, count: number) {
        setPlayCountOverrides((prev) => ({ ...prev, [trackId]: count }));
        setQueue((q) => q.map((t) => (t.id === trackId ? { ...t, play_count: count } : t)));
        setCurrentTrack((c) => (c && c.id === trackId ? { ...c, play_count: count } : c));
    }

    async function report(
        trackId: string,
        event: "ended" | "seek",
        positionSeconds?: number,
    ) {
        const pid = playbackIdRef.current;
        if (!pid) return;
        try {
            const count = await reportPlay(trackId, {
                playback_id: pid,
                event,
                position_seconds: positionSeconds,
            });
            applyCount(trackId, count);
        } catch (err) {
            console.error("Failed to report play event:", err);
        }
    }

    // A new playback session = a new track becomes the current one.
    const beginPlayback = (track: Track) => {
        playbackIdRef.current = crypto.randomUUID();
        setCurrentTrack(track);
        setIsPlaying(true);
        setCurrentTime(0);
    };

    const playTrack = (track: Track, trackList?: Track[], playlistId?: string) => {
        setCurrentPlaylistId(playlistId || null);

        if (trackList) {
            setQueue(trackList);
            const idx = trackList.findIndex((t) => t.id === track.id);
            setCurrentIndex(idx !== -1 ? idx : 0);
        }

        if (currentTrack?.id === track.id) {
            setIsPlaying(!isPlaying);
        } else {
            beginPlayback(track);
        }
    };

    const playNext = () => {
        if (currentIndex === null || queue.length === 0) return;
        if (currentIndex < queue.length - 1) {
            const next = queue[currentIndex + 1];
            setCurrentIndex(currentIndex + 1);
            beginPlayback(next);
        } else {
            setIsPlaying(false);
        }
    };

    const playPrev = () => {
        if (currentIndex === null || queue.length === 0) return;
        if (currentIndex > 0) {
            const prev = queue[currentIndex - 1];
            setCurrentIndex(currentIndex - 1);
            beginPlayback(prev);
        } else {
            // Restart of the same track = a retry: reuse the playback_id.
            if (audioRef.current) audioRef.current.currentTime = 0;
            setCurrentTime(0);
            setIsPlaying(true);
        }
    };

    const removeTrack = (trackId: string) => {
        const idx = queue.findIndex((t) => t.id === trackId);
        if (idx === -1 && currentTrack?.id !== trackId) return;

        const nextQueue = queue.filter((t) => t.id !== trackId);
        setQueue(nextQueue);

        if (currentTrack?.id === trackId) {
            const next = idx !== -1 && idx < nextQueue.length ? nextQueue[idx] : null;
            if (next) {
                beginPlayback(next);
                setCurrentIndex(idx);
            } else {
                setCurrentTrack(null);
                setCurrentIndex(null);
                setIsPlaying(false);
                setCurrentTime(0);
                setDuration(0);
            }
        } else if (idx !== -1 && currentIndex !== null && idx < currentIndex) {
            setCurrentIndex(currentIndex - 1);
        }
    };

    // Fires once per completed seek; only a manual jump strictly past the midpoint counts.
    const handleSeeked = () => {
        const el = audioRef.current;
        if (!el || !currentTrack || duration <= 0) return;
        if (el.currentTime > duration / 2) {
            report(currentTrack.id, "seek", el.currentTime);
        }
    };

    // Natural completion: report `ended` for the current track, then advance.
    const handleEnded = () => {
        if (currentTrack) report(currentTrack.id, "ended");
        playNext();
    };

    return (
        <PlayerContext.Provider value={{
            currentTrack, isPlaying, volume, currentTime, duration, playCountOverrides,
            playTrack, togglePlay: () => setIsPlaying(!isPlaying),
            setVolume: setVolumeState,
            seek: (time) => { if (audioRef.current) { audioRef.current.currentTime = time; setCurrentTime(time); } },
            playNext, playPrev, removeTrack,
            hasNext: currentIndex !== null && currentIndex < queue.length - 1,
            hasPrev: currentIndex !== null && currentIndex > 0,
            currentPlaylistId
        }}>
            {currentTrack && (
                <audio
                    key={currentTrack.id}
                    ref={audioRef}
                    src={`/api/v1/tracks/${currentTrack.id}/stream`}
                    onEnded={handleEnded}
                    onSeeked={handleSeeked}
                    onTimeUpdate={(e) => setCurrentTime(e.currentTarget.currentTime)}
                    onLoadedMetadata={(e) => setDuration(e.currentTarget.duration)}
                />
            )}
            {children}
        </PlayerContext.Provider>
    );
}//