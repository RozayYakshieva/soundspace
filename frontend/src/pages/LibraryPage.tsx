import { useEffect, useRef, useState } from "react";
import { SESSION_LIFETIME_MS, useAuth } from "../auth-context";
import type { Notice } from "../auth-context";
import { listTracks, uploadTrackCover, ApiError, type Track } from "../api";
import { usePlayer } from "../PlayerContext";
import { Equalizer } from "../components/Equalizer";
import { NoticeBanner } from "../components/NoticeBanner";
import { UploadForm } from "../components/UploadForm";
import { TrackCover } from "../components/TrackCover";
import { ListIcon, LogoutIcon, NoteIcon, PlayIcon, PauseIcon, SearchIcon, SpinnerIcon, UploadIcon } from "../icons";
import './PlaylistsPage.css';
import { CreatePlaylistForm } from "../components/CreatePlaylistForm";

const dateFmt = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "long", hour: "2-digit", minute: "2-digit" });

function formatDuration(seconds: number): string {
    if (!Number.isFinite(seconds)) return "0:00";
    const totalSeconds = Math.floor(seconds);
    const m = Math.floor(totalSeconds / 60);
    const s = totalSeconds % 60;
    return `${m}:${s.toString().padStart(2, "0")}`;
}

export default function LibraryPage() {
    const { user, signOut } = useAuth();
    const { playTrack, currentTrack, isPlaying } = usePlayer();

    const [pending, setPending] = useState(false);
    const [now, setNow] = useState(() => Date.now());
    const [showUpload, setShowUpload] = useState(false);
    const [refreshKey, setRefreshKey] = useState(0);
    const [notice, setNotice] = useState<Notice | null>(null);
    const headingRef = useRef<HTMLHeadingElement>(null);
    const [tracks, setTracks] = useState<Track[]>([]);
    const [isLoadingTracks, setIsLoadingTracks] = useState(true);

    // Cover upload state
    const [coverVersions, setCoverVersions] = useState<Record<string, number>>({});
    const [coverErrors, setCoverErrors] = useState<Record<string, string>>({});
    const [coverBusyId, setCoverBusyId] = useState<string | null>(null);
    const coverInputRefs = useRef<Record<string, HTMLInputElement | null>>({});

    const [currentTrackIndex, setCurrentTrackIndex] = useState<number | null>(null);
    const [isPlaying, setIsPlaying] = useState(false);

    // NEW: state for the playlist creation form
    const [showPlaylistForm, setShowPlaylistForm] = useState(false);
    const [playlistRefreshKey, setPlaylistRefreshKey] = useState(0);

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
            .then((data) => { if (mounted) { setTracks(data); setIsLoadingTracks(false); } })
            .catch((err) => { if (mounted) { console.error("Failed to load tracks:", err); setIsLoadingTracks(false); } });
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

    const currentTrack = currentTrackIndex !== null ? tracks[currentTrackIndex] : null;

    function handlePlayTrack(track: Track) {
        const index = tracks.findIndex(t => t.id === track.id);
        if (index !== -1) {
            if (currentTrackIndex === index) {
                setIsPlaying(!isPlaying);
            } else {
                setCurrentTrackIndex(index);
                setIsPlaying(true);
            }
        }
    }

    function handleNext() {
        if (currentTrackIndex === null) return;
        if (currentTrackIndex < tracks.length - 1) {
            setCurrentTrackIndex(currentTrackIndex + 1);
            setIsPlaying(true);
        } else {
            setIsPlaying(false);
        }
    }

    function handlePrev() {
        if (currentTrackIndex === null) return;
        if (currentTrackIndex > 0) {
            setCurrentTrackIndex(currentTrackIndex - 1);
            setIsPlaying(true);
        } else {
            setIsPlaying(true);
        }
    }
    const fraction = Math.max(0, Math.min(1, Math.max(0, expiresAt - now) / SESSION_LIFETIME_MS));

    async function handleLogout() { if (pending) return; setPending(true); await signOut(); }
    function handleUploadSuccess() { setShowUpload(false); setRefreshKey((k) => k + 1); setNotice({ kind: "success", text: "Track added to your library!" }); }

    async function handleCoverChange(track: Track, file: File | null) {
        if (!file) return;
        setCoverBusyId(track.id);
        setCoverErrors((prev) => ({ ...prev, [track.id]: "" }));
        try {
            const updated = await uploadTrackCover(track.id, file);
            // success → update both views with the saved cover
            setTracks((prev) => prev.map((t) =>
                t.id === track.id ? { ...t, cover_available: updated.cover_available } : t,
            ));
            setCoverVersions((prev) => ({ ...prev, [track.id]: Date.now() }));
            setNotice({ kind: "success", text: "Cover updated!" });
        } catch (err) {
            // rejected upload → displayed cover stays unchanged
            const message = err instanceof ApiError
                ? (err.errors.image || err.errors.cover || err.message)
                : "Cover upload failed. Please try again.";
            setCoverErrors((prev) => ({ ...prev, [track.id]: message }));
        } finally {
            setCoverBusyId(null);
            const input = coverInputRefs.current[track.id];
            if (input) input.value = "";
        }
    }

    return (
        <div className="lib">
            <header className="lib-header">
                <div className="lib-header__inner">
                    <div className="brand"><span className="brand__mark"><NoteIcon size={20} /></span><span className="brand__name">SoundSpace</span></div>
                    <Equalizer bars={5} className="equalizer--mini" />
                    <div className="lib-user"><span className="lib-user__avatar" aria-hidden="true">{displayName.charAt(0).toUpperCase()}</span><span className="lib-user__meta"><strong>{displayName}</strong><small>{user.email}</small></span></div>
                    <button className="btn btn--ghost" onClick={handleLogout} disabled={pending} aria-busy={pending}>{pending ? <SpinnerIcon size={18} /> : <LogoutIcon size={18} />} Log out</button>
                </div>
            </header>

            <main className="lib-main">
                <h1 className="lib-greeting" tabIndex={-1} ref={headingRef}>Welcome back, {displayName}!</h1>
                <section className="session" aria-label="Session status">
                    <div className="session__row"><span className="session__dot" aria-hidden="true" /><strong>Session active</strong><span className="session__email">{user.email}</span></div>
                    <div className="session__bar" role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(fraction * 100)} aria-label="Time remaining in session"><span className="session__fill" style={{ width: `${fraction * 100}%` }} /></div>
                    <p className="session__meta">Signed in {dateFmt.format(user.issuedAt)} · session valid until {dateFmt.format(expiresAt)}</p>
                </section>

                <div style={{ textAlign: "center", margin: "24px 0" }}>
                    {notice && <div style={{ maxWidth: 520, margin: "0 auto 16px" }}><NoticeBanner notice={notice} onDismiss={() => setNotice(null)} /></div>}
                    <div style={{ display: "flex", gap: "12px", justifyContent: "center", flexWrap: "wrap" }}>
                        <button type="button" className="btn btn--primary" style={{ width: "auto" }} onClick={() => setShowUpload((v) => !v)}>
                            <UploadIcon size={18} />{showUpload ? "Hide upload form" : "Upload track"}
                        </button>
                        <button type="button" className="btn btn--primary" style={{ width: "auto" }} onClick={() => setShowPlaylistForm((v) => !v)}>
                            <ListIcon size={18} />{showPlaylistForm ? "Hide playlist form" : "Create playlist"}
                        </button>
                    </div>
                    <button type="button" className="btn btn--primary" style={{ width: "auto", margin: "0 auto" }} onClick={() => setShowUpload((v) => !v)}><UploadIcon size={18} />{showUpload ? "Hide upload form" : "Upload track"}</button>
                </div>
                {showUpload && <div className="card" style={{ maxWidth: 520, margin: "0 auto 24px" }}><h2 className="card__title" style={{ textAlign: "center", marginBottom: 20 }}>Add a new track</h2><UploadForm key={refreshKey} onSuccess={handleUploadSuccess} /></div>}

                {showPlaylistForm && (
                    <div className="card" style={{ maxWidth: 520, margin: "0 auto 24px" }}>
                        <h2 className="card__title" style={{ textAlign: "center", marginBottom: 20 }}>Create a new playlist</h2>
                        <CreatePlaylistForm
                            onCreated={() => {
                                setShowPlaylistForm(false);
                                setPlaylistRefreshKey((k) => k + 1);
                            }}
                            onCancel={() => setShowPlaylistForm(false)}
                        />
                    </div>
                )}

                <section aria-labelledby="library-heading" style={{ marginTop: "32px" }}>
                    <h2 id="library-heading" style={{ fontSize: "20px", fontWeight: 700, marginBottom: "16px" }}>Your Tracks</h2>
                    {isLoadingTracks ? (
                        <div style={{ display: "flex", justifyContent: "center", padding: "40px", color: "var(--muted)" }}><SpinnerIcon size={24} /><span style={{ marginLeft: "8px" }}>Loading your library...</span></div>
                    ) : tracks.length === 0 ? (
                        <section className="empty"><div className="empty__stage" aria-hidden="true"><div className="vinyl vinyl--small"><div className="vinyl__label"><NoteIcon size={20} /></div></div></div><h2 className="empty__title">Your library is empty</h2><p className="empty__text">Your tracks will live here. Upload music, build playlists and find anything in seconds.</p></section>
                    ) : (
                        <ul className="track-list">
                            {tracks.map((track) => {
                                const isThisPlaying = currentTrack?.id === track.id && isPlaying;
                                return (
                                    <li key={track.id} className="track-card track-card--row">
                                        <TrackCover
                                            trackId={track.id}
                                            coverAvailable={track.cover_available}
                                            version={coverVersions[track.id] ?? 0}
                                        />
                                        <button className="player__btn" style={{ width: "36px", height: "36px" }} onClick={() => playTrack(track, tracks)} aria-label={isThisPlaying ? "Pause" : "Play"} type="button">
                                            {isThisPlaying ? <PauseIcon size={18} /> : <PlayIcon size={18} />}
                                        </button>
                                        <div style={{ minWidth: 0 }}>
                                            <div style={{ fontWeight: 600, fontSize: "15px", whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>{track.title}</div>
                                            <div style={{ color: "var(--muted)", fontSize: "13px" }}>{track.author}</div>
                                        </div>
                                        <div style={{ color: "var(--faint)", fontSize: "13px", fontVariantNumeric: "tabular-nums", minWidth: "40px", textAlign: "right" }}>{formatDuration(track.duration_seconds)}</div>
                                        <div style={{ color: "var(--faint)", fontSize: "13px", display: "flex", alignItems: "center", gap: "4px", minWidth: "30px" }}><PlayIcon size={14} /> {track.play_count}</div>
                                        <button
                                            type="button"
                                            className="track-cover-btn"
                                            disabled={coverBusyId === track.id}
                                            aria-busy={coverBusyId === track.id}
                                            title="Upload cover"
                                            onClick={() => coverInputRefs.current[track.id]?.click()}
                                        >
                                            <UploadIcon size={16} />
                                        </button>
                                        <input
                                            ref={(el) => { coverInputRefs.current[track.id] = el; }}
                                            type="file"
                                            accept="image/png,image/jpeg,.png,.jpg,.jpeg"
                                            style={{ display: "none" }}
                                            onChange={(e) => handleCoverChange(track, e.target.files?.[0] ?? null)}
                                        />
                                        {coverErrors[track.id] && (
                                            <p className="track-cover-error" role="alert">{coverErrors[track.id]}</p>
                                        )}
                                    </li>
                                );
                            })}
                        </ul>
                    )}
                </section>

                <section aria-labelledby="playlists-heading" style={{ marginTop: "40px" }}>
                    <h2 id="playlists-heading" style={{ fontSize: "20px", fontWeight: 700, marginBottom: "16px" }}>Your playlists</h2>
                    <PlaylistsPage key={playlistRefreshKey} />
                </section>

                <section className="tiles" aria-label="What SoundSpace offers" style={{ marginTop: "40px" }}>
                    <article className="tile"><span className="tile__icon tile__icon--violet"><UploadIcon size={20} /></span><h3>Track uploads</h3><p>Keep audio files in your own space and listen from anywhere.</p></article>
                    <article className="tile"><span className="tile__icon tile__icon--orchid"><ListIcon size={20} /></span><h3>Playlists</h3><p>Group tracks into collections for a mood, a task or a moment.</p></article>
                    <article className="tile"><span className="tile__icon tile__icon--iris"><SearchIcon size={20} /></span><h3>Instant search</h3><p>Find music by track title or artist in an instant.</p></article>
                </section>
            </main>
        </div>
    );
}