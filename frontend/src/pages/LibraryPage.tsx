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

    // Track list state
    const [tracks, setTracks] = useState<Track[]>([]);
    const [isLoadingTracks, setIsLoadingTracks] = useState(true);

    // Player state
    const [currentTrack, setCurrentTrack] = useState<Track | null>(null);
    const [isPlaying, setIsPlaying] = useState(false);

    useEffect(() => {
        headingRef.current?.focus();
        const timer = window.setInterval(() => setNow(Date.now()), 60_000);
        return () => window.clearInterval(timer);
    }, []);

    // Fetch tracks from backend whenever refreshKey changes (e.g., after a successful upload)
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

        return () => {
            mounted = false;
            controller.abort();
        };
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
        setRefreshKey((k) => k + 1); // Triggers the useEffect to re-fetch tracks
        setNotice({ kind: "success", text: "Track added to your library!" });
    }

    function handlePlayTrack(track: Track) {
        if (currentTrack?.id === track.id) {
            setIsPlaying(!isPlaying); // Toggle play/pause for the same track
        } else {
            setCurrentTrack(track);   // Load new track
            setIsPlaying(true);       // Auto-play it
        }
    }

    return (
        <div className="lib">
            <header className="lib-header">
                <div className="lib-header__inner">
                    <div className="brand">
                        <span className="brand__mark">
                            <NoteIcon size={20} />
                        </span>
                        <span className="brand__name">SoundSpace</span>
                    </div>
                    <Equalizer bars={5} className="equalizer--mini" />
                    <div className="lib-user">
                        <span className="lib-user__avatar" aria-hidden="true">
                            {displayName.charAt(0).toUpperCase()}
                        </span>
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

            {/* Add bottom padding if player is visible so content isn't hidden behind it */}
            <main className="lib-main" style={{ paddingBottom: currentTrack ? "100px" : "56px" }}>
                <h1 className="lib-greeting" tabIndex={-1} ref={headingRef}>
                    Welcome back, {displayName}!
                </h1>

                <section className="session" aria-label="Session status">
                    <div className="session__row">
                        <span className="session__dot" aria-hidden="true" />
                        <strong>Session active</strong>
                        <span className="session__email">{user.email}</span>
                    </div>
                    <div
                        className="session__bar"
                        role="progressbar"
                        aria-valuemin={0}
                        aria-valuemax={100}
                        aria-valuenow={Math.round(fraction * 100)}
                        aria-label="Time remaining in session"
                    >
                        <span className="session__fill" style={{ width: `${fraction * 100}%` }} />
                    </div>
                    <p className="session__meta">
                        Signed in {dateFmt.format(user.issuedAt)} · session valid until {dateFmt.format(expiresAt)}
                    </p>
                </section>

                {/* ---- Upload Section ---- */}
                <div style={{ textAlign: "center", margin: "24px 0" }}>
                    {notice && (
                        <div style={{ maxWidth: 520, margin: "0 auto 16px" }}>
                            <NoticeBanner notice={notice} onDismiss={() => setNotice(null)} />
                        </div>
                    )}
                    <button
                        type="button"
                        className="btn btn--primary"
                        style={{ width: "auto", margin: "0 auto" }}
                        onClick={() => setShowUpload((v) => !v)}
                    >
                        <UploadIcon size={18} />
                        {showUpload ? "Hide upload form" : "Upload track"}
                    </button>
                </div>

                {showUpload && (
                    <div className="card" style={{ maxWidth: 520, margin: "0 auto 24px" }}>
                        <h2 className="card__title" style={{ textAlign: "center", marginBottom: 20 }}>
                            Add a new track
                        </h2>
                        <UploadForm key={refreshKey} onSuccess={handleUploadSuccess} />
                    </div>
                )}

                {/* ---- Track List Section ---- */}
                <section aria-labelledby="library-heading" style={{ marginTop: "32px" }}>
                    <h2 id="library-heading" style={{ fontSize: "20px", fontWeight: 700, marginBottom: "16px" }}>
                        Your Tracks
                    </h2>

                    {isLoadingTracks ? (
                        <div style={{ display: "flex", justifyContent: "center", padding: "40px", color: "var(--muted)" }}>
                            <SpinnerIcon size={24} /> <span style={{ marginLeft: "8px" }}>Loading your library...</span>
                        </div>
                    ) : tracks.length === 0 ? (
                        <section className="empty">
                            <div className="empty__stage" aria-hidden="true">
                                <div className="vinyl vinyl--small">
                                    <div className="vinyl__label">
                                        <NoteIcon size={20} />
                                    </div>
                                </div>
                            </div>
                            <h2 className="empty__title">Your library is empty</h2>
                            <p className="empty__text">
                                Your tracks will live here. Upload music, build playlists and find anything in seconds.
                            </p>
                        </section>
                    ) : (
                        <ul className="track-list">
                            {tracks.map((track) => {
                                const isThisPlaying = currentTrack?.id === track.id && isPlaying;
                                return (
                                    <li key={track.id} className="track-card">
                                        <button
                                            className="player__btn"
                                            style={{ width: "36px", height: "36px" }}
                                            onClick={() => handlePlayTrack(track)}
                                            aria-label={isThisPlaying ? "Pause" : "Play"}
                                        >
                                            {isThisPlaying ? <PauseIcon size={18} /> : <PlayIcon size={18} />}
                                        </button>

                                        <div style={{ minWidth: 0 }}>
                                            <div style={{ fontWeight: 600, fontSize: "15px", whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>
                                                {track.title}
                                            </div>
                                            <div style={{ color: "var(--muted)", fontSize: "13px" }}>
                                                {track.author}
                                            </div>
                                        </div>

                                        <div style={{ color: "var(--faint)", fontSize: "13px", fontVariantNumeric: "tabular-nums" }}>
                                            {formatDuration(track.duration_seconds)}
                                        </div>

                                        <div style={{ color: "var(--faint)", fontSize: "13px", display: "flex", alignItems: "center", gap: "4px" }}>
                                            <PlayIcon size={14} /> {track.play_count}
                                        </div>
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
                    <article className="tile">
                        <span className="tile__icon tile__icon--violet">
                            <UploadIcon size={20} />
                        </span>
                        <h3>Track uploads</h3>
                        <p>Keep audio files in your own space and listen from anywhere.</p>
                    </article>
                    <article className="tile">
                        <span className="tile__icon tile__icon--orchid">
                            <ListIcon size={20} />
                        </span>
                        <h3>Playlists</h3>
                        <p>Group tracks into collections for a mood, a task or a moment.</p>
                    </article>
                    <article className="tile">
                        <span className="tile__icon tile__icon--iris">
                            <SearchIcon size={20} />
                        </span>
                        <h3>Instant search</h3>
                        <p>Find music by track title or artist in an instant.</p>
                    </article>
                </section>
            </main>

            {/* ---- Persistent Bottom Player ---- */}
            {currentTrack && (
                <Player
                    track={currentTrack}
                    isPlaying={isPlaying}
                    onTogglePlay={() => setIsPlaying(!isPlaying)}
                />
            )}
        </div>
    );
}