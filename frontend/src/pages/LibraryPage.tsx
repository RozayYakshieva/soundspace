import { useEffect, useRef, useState } from "react";
import { SESSION_LIFETIME_MS, useAuth } from "../auth-context";
import type { Notice } from "../auth-context";
import { listTracks, type Track } from "../api";
import { Equalizer } from "../components/Equalizer";
import { NoticeBanner } from "../components/NoticeBanner";
import { Player } from "../components/Player";
import { UploadForm } from "../components/UploadForm";
import { ListIcon, LogoutIcon, NoteIcon, PlayIcon, PauseIcon, SearchIcon, SpinnerIcon, UploadIcon } from "../icons";
import { PlaylistsPage } from "./PlaylistsPage";
import './PlaylistsPage.css';

const dateFmt = new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "long",
    hour: "2-digit",
    minute: "2-digit",
});

function formatDuration(seconds: number): string {
    const m = Math.floor(seconds / 60);
    const s = seconds % 60;
    return `${m}:${s.toString().padStart(2, "0")}`;
}

export default function LibraryPage() {
    const { user, signOut } = useAuth();
    const [pending, setPending] = useState(false);
    const [now, setNow] = useState(() => Date.now());
    const [showUpload, setShowUpload] = useState(false);
    const [refreshKey, setRefreshKey] = useState(0);
    const [notice, setNotice] = useState<Notice | null>(null);
    const headingRef = useRef<HTMLHeadingElement>(null);

    const [tracks, setTracks] = useState<Track[]>([]);
    const [isLoadingTracks, setIsLoadingTracks] = useState(true);

    // CHANGED: Track index instead of object
    const [currentTrackIndex, setCurrentTrackIndex] = useState<number | null>(null);
    const [isPlaying, setIsPlaying] = useState(false);

    useEffect(() => {
        headingRef.current?.focus();
        const timer = window.setInterval(() => setNow(Date.now()), 60_000);
        return () => window.clearInterval(timer);
    }, []);

    useEffect(() => {
        const controller = new AbortController();
        let mounted = true;

        setIsLoadingTracks(true);
        listTracks(controller.signal)
            .then((data) => {
                if (mounted) {
                    setTracks(data);
                    setIsLoadingTracks(false);
                }
            })
            .catch((err) => {
                if (mounted) {
                    console.error("Failed to load tracks:", err);
                    setIsLoadingTracks(false);
                }
            });

        return () => { mounted = false; controller.abort(); };
    }, [refreshKey]);

    if (!user) return null;

    const displayName = user.name ?? user.email.split("@")[0];
    const expiresAt = user.issuedAt + SESSION_LIFETIME_MS;
    const remaining = Math.max(0, expiresAt - now);
    const fraction = Math.max(0, Math.min(1, remaining / SESSION_LIFETIME_MS));

    async function handleLogout() {
        if (pending) return;
        setPending(true);
        await signOut();
    }

    function handleUploadSuccess() {
        setShowUpload(false);
        setRefreshKey((k) => k + 1);
        setNotice({ kind: "success", text: "Track added to your library!" });
    }

    // Derive current track from index
    const currentTrack = currentTrackIndex !== null ? tracks[currentTrackIndex] : null;

    function handlePlayTrack(track: Track) {
        const index = tracks.findIndex(t => t.id === track.id);
        if (index !== -1) {
            if (currentTrackIndex === index) {
                setIsPlaying(!isPlaying); // Toggle if same track
            } else {
                setCurrentTrackIndex(index); // Load new track
                setIsPlaying(true);
            }
        }
    }

    // NEW: Handle Next Track
    function handleNext() {
        if (currentTrackIndex === null) return;
        if (currentTrackIndex < tracks.length - 1) {
            setCurrentTrackIndex(currentTrackIndex + 1);
            setIsPlaying(true); // Auto-play the next one
        } else {
            setIsPlaying(false); // End of list
        }
    }

    // NEW: Handle Previous Track
    function handlePrev() {
        if (currentTrackIndex === null) return;
        if (currentTrackIndex > 0) {
            setCurrentTrackIndex(currentTrackIndex - 1);
            setIsPlaying(true);
        } else {
            // If at the start, just restart current track
            setIsPlaying(true);
        }
    }

    return (
        <div className="lib">
            <header className="lib-header">
                <div className="lib-header__inner">
                    <div className="brand">
                        <span className="brand__mark"><NoteIcon size={20} /></span>
                        <span className="brand__name">SoundSpace</span>
                    </div>
                    <Equalizer bars={5} className="equalizer--mini" />
                    <div className="lib-user">
                        <span className="lib-user__avatar" aria-hidden="true">{displayName.charAt(0).toUpperCase()}</span>
                        <span className="lib-user__meta">
                            <strong>{displayName}</strong>
                            <small>{user.email}</small>
                        </span>
                    </div>
                    <button className="btn btn--ghost" onClick={handleLogout} disabled={pending} aria-busy={pending}>
                        {pending ? <SpinnerIcon size={18} /> : <LogoutIcon size={18} />} Log out
                    </button>
                </div>
            </header>

            <main className="lib-main" style={{ paddingBottom: currentTrack ? "100px" : "56px" }}>
                <h1 className="lib-greeting" tabIndex={-1} ref={headingRef}>Welcome back, {displayName}!</h1>

                <section className="session" aria-label="Session status">
                    <div className="session__row">
                        <span className="session__dot" aria-hidden="true" />
                        <strong>Session active</strong>
                        <span className="session__email">{user.email}</span>
                    </div>
                    <div className="session__bar" role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(fraction * 100)} aria-label="Time remaining in session">
                        <span className="session__fill" style={{ width: `${fraction * 100}%` }} />
                    </div>
                    <p className="session__meta">Signed in {dateFmt.format(user.issuedAt)} · session valid until {dateFmt.format(expiresAt)}</p>
                </section>

                <div style={{ textAlign: "center", margin: "24px 0" }}>
                    {notice && <div style={{ maxWidth: 520, margin: "0 auto 16px" }}><NoticeBanner notice={notice} onDismiss={() => setNotice(null)} /></div>}
                    <button type="button" className="btn btn--primary" style={{ width: "auto", margin: "0 auto" }} onClick={() => setShowUpload((v) => !v)}>
                        <UploadIcon size={18} />{showUpload ? "Hide upload form" : "Upload track"}
                    </button>
                </div>

                {showUpload && (
                    <div className="card" style={{ maxWidth: 520, margin: "0 auto 24px" }}>
                        <h2 className="card__title" style={{ textAlign: "center", marginBottom: 20 }}>Add a new track</h2>
                        <UploadForm key={refreshKey} onSuccess={handleUploadSuccess} />
                    </div>
                )}

                <section aria-labelledby="library-heading" style={{ marginTop: "32px" }}>
                    <h2 id="library-heading" style={{ fontSize: "20px", fontWeight: 700, marginBottom: "16px" }}>Your Tracks</h2>

                    {isLoadingTracks ? (
                        <div style={{ display: "flex", justifyContent: "center", padding: "40px", color: "var(--muted)" }}>
                            <SpinnerIcon size={24} /> <span style={{ marginLeft: "8px" }}>Loading your library...</span>
                        </div>
                    ) : tracks.length === 0 ? (
                        <section className="empty">
                            <div className="empty__stage" aria-hidden="true">
                                <div className="vinyl vinyl--small"><div className="vinyl__label"><NoteIcon size={20} /></div></div>
                            </div>
                            <h2 className="empty__title">Your library is empty</h2>
                            <p className="empty__text">Your tracks will live here. Upload music, build playlists and find anything in seconds.</p>
                        </section>
                    ) : (
                        <ul className="track-list">
                            {tracks.map((track, index) => {
                                const isThisPlaying = currentTrackIndex === index && isPlaying;
                                return (
                                    <li key={track.id} className="track-card">
                                        <button className="player__btn" style={{ width: "36px", height: "36px" }} onClick={() => handlePlayTrack(track)} aria-label={isThisPlaying ? "Pause" : "Play"}>
                                            {isThisPlaying ? <PauseIcon size={18} /> : <PlayIcon size={18} />}
                                        </button>
                                        <div style={{ minWidth: 0 }}>
                                            <div style={{ fontWeight: 600, fontSize: "15px", whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>{track.title}</div>
                                            <div style={{ color: "var(--muted)", fontSize: "13px" }}>{track.author}</div>
                                        </div>
                                        <div style={{ color: "var(--faint)", fontSize: "13px", fontVariantNumeric: "tabular-nums" }}>{formatDuration(track.duration_seconds)}</div>
                                        <div style={{ color: "var(--faint)", fontSize: "13px", display: "flex", alignItems: "center", gap: "4px" }}><PlayIcon size={14} /> {track.play_count}</div>
                                    </li>
                                );
                            })}
                        </ul>
                    )}
                </section>

                <section aria-labelledby="playlists-heading" style={{ marginTop: "40px" }}>
                    <h2 id="playlists-heading" style={{ fontSize: "20px", fontWeight: 700, marginBottom: "16px" }}>Your playlists</h2>
                    <PlaylistsPage />
                </section>

                <section className="tiles" aria-label="What SoundSpace offers" style={{ marginTop: "40px" }}>
                    <article className="tile"><span className="tile__icon tile__icon--violet"><UploadIcon size={20} /></span><h3>Track uploads</h3><p>Keep audio files in your own space and listen from anywhere.</p></article>
                    <article className="tile"><span className="tile__icon tile__icon--orchid"><ListIcon size={20} /></span><h3>Playlists</h3><p>Group tracks into collections for a mood, a task or a moment.</p></article>
                    <article className="tile"><span className="tile__icon tile__icon--iris"><SearchIcon size={20} /></span><h3>Instant search</h3><p>Find music by track title or artist in an instant.</p></article>
                </section>
            </main>

            {currentTrack && (
                <Player
                    track={currentTrack}
                    isPlaying={isPlaying}
                    onTogglePlay={() => setIsPlaying(!isPlaying)}
                    onNext={handleNext}
                    onPrev={handlePrev}
                    hasNext={currentTrackIndex !== null && currentTrackIndex < tracks.length - 1}
                    hasPrev={currentTrackIndex !== null && currentTrackIndex > 0}
                />
            )}
        </div>
    );
}

/* ============ Плейлисты: обложки и треки (#21, #54) ============ */

.playlist-cover-img { width: 100%; height: 100%; object-fit: cover; border-radius: 8px; display: block; }
.playlist-cover-placeholder { font-size: 2rem; }
.playlist-actions { display: flex; flex-direction: column; gap: 8px; margin-top: 8px; }
.cover-upload-btn, .add-tracks-btn { padding: 6px 12px; background: var(--surface-2, #282833); color: var(--text, #f4f3f8); border: 1px solid var(--line, #343442); border-radius: 6px; font-size: 0.85rem; cursor: pointer; transition: background 0.2s; }
.cover-upload-btn:hover:not(:disabled), .add-tracks-btn:hover:not(:disabled) { background: var(--line, #343442); }
.cover-upload-btn:disabled, .add-tracks-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.cover-upload-error { color: var(--rose, #fb7185); font-size: 0.8rem; margin: 4px 0 0; }
.modal-overlay { position: fixed; inset: 0; background: rgba(0,0,0,0.7); display: flex; align-items: center; justify-content: center; z-index: 1000; padding: 16px; }
.modal { background: var(--surface, #202028); border: 1px solid var(--line, #343442); border-radius: 12px; padding: 24px; max-width: 500px; width: 100%; max-height: 80vh; overflow-y: auto; color: var(--text, #f4f3f8); }
.modal h2 { margin: 0 0 16px; font-size: 1.25rem; }
.modal-error { color: var(--rose, #fb7185); margin: 8px 0; }
.track-list-modal { list-style: none; padding: 0; margin: 0 0 16px; }
.track-list-item { display: flex; justify-content: space-between; align-items: center; padding: 12px 0; border-bottom: 1px solid var(--line, #343442); gap: 12px; }
.track-list-item:last-child { border-bottom: none; }
.track-list-item__info { display: flex; flex-direction: column; gap: 4px; min-width: 0; flex: 1; }
.track-list-item__info strong { color: var(--text, #f4f3f8); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.track-list-item__info span { color: var(--muted, #aba9be); font-size: 0.85rem; }
.add-track-btn { padding: 6px 12px; background: var(--grad-primary, linear-gradient(135deg, #6d28d9, #9333ea 50%, #c026d3)); color: var(--on-primary, #fff); border: none; border-radius: 6px; font-size: 0.85rem; cursor: pointer; flex-shrink: 0; }
.add-track-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.modal-close-btn { width: 100%; padding: 10px; background: var(--surface-2, #282833); color: var(--text, #f4f3f8); border: 1px solid var(--line, #343442); border-radius: 8px; cursor: pointer; }
.modal-close-btn:hover { background: var(--line, #343442); }