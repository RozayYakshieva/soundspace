import { useEffect, useRef, useState } from "react";
import { ApiError, listTracks } from "../api";
import type { Track } from "../api";
import { useAuth } from "../auth-context";
import type { SessionUser } from "../auth-context";
import { Equalizer } from "../components/Equalizer";
import { NoticeBanner } from "../components/NoticeBanner";
import { ListIcon, LogoutIcon, NoteIcon, SearchIcon, SpinnerIcon, UploadIcon } from "../icons";
import { PlaylistsPage } from "./PlaylistsPage";
import './PlaylistsPage.css';

const dateFmt = new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "long",
    hour: "2-digit",
    minute: "2-digit",
});

type TrackListState =
    | { status: "loading" }
    | { status: "error" }
    | { status: "ready"; tracks: Track[] };

function formatDuration(seconds: number) {
    const rounded = Math.round(seconds);
    return `${Math.floor(rounded / 60)}:${String(rounded % 60).padStart(2, "0")}`;
}

export default function LibraryPage({ user }: { user: SessionUser }) {
    const { notice, dismissNotice, signOut, expireSession } = useAuth();
    const [trackList, setTrackList] = useState<TrackListState>({ status: "loading" });
    const [trackRequest, setTrackRequest] = useState(0);
    const [pending, setPending] = useState(false);
    const [now, setNow] = useState(() => Date.now());
    const headingRef = useRef<HTMLHeadingElement>(null);

    useEffect(() => {
        headingRef.current?.focus();
        const timer = window.setInterval(() => setNow(Date.now()), 60_000);
        return () => window.clearInterval(timer);
    }, []);

    useEffect(() => {
        const controller = new AbortController();
        listTracks(controller.signal)
            .then((tracks) => {
                if (!controller.signal.aborted) setTrackList({ status: "ready", tracks });
            })
            .catch((error: unknown) => {
                if (controller.signal.aborted) return;
                if (error instanceof ApiError && error.status === 401) expireSession();
                else setTrackList({ status: "error" });
            });
        return () => controller.abort();
    }, [expireSession, trackRequest]);

    const displayName = user.name;
    const sessionDuration = user.expiresAt - user.issuedAt;
    const serverNow = user.serverTime + now - user.checkedAt;
    const fraction = Math.max(0, Math.min(1, (user.expiresAt - serverNow) / sessionDuration));

    function retryTracks() {
        setTrackList({ status: "loading" });
        setTrackRequest((request) => request + 1);
    }

    async function handleLogout() {
        if (pending) return;
        setPending(true);
        try {
            await signOut();
        } finally {
            setPending(false);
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

            <main className="lib-main">
                <h1 className="lib-greeting" tabIndex={-1} ref={headingRef}>
                    Welcome back, {displayName}!
                </h1>

                {notice && <NoticeBanner notice={notice} onDismiss={dismissNotice} />}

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
                        Signed in {dateFmt.format(user.issuedAt)} · session valid until {dateFmt.format(user.expiresAt)}
                    </p>
                </section>

                {trackList.status === "loading" && <p role="status">Loading your tracks…</p>}
                {trackList.status === "error" && (
                    <section>
                        <p role="alert">Could not load your tracks.</p>
                        <button type="button" className="btn btn--ghost" onClick={retryTracks}>Try again</button>
                    </section>
                )}
                {trackList.status === "ready" && (trackList.tracks.length ? (
                    <section aria-labelledby="tracks-heading">
                        <h2 id="tracks-heading">Your tracks</h2>
                        <ul className="track-list">
                            {trackList.tracks.map((track) => (
                                <li key={track.id}>
                                    <NoteIcon size={20} />
                                    <div>
                                        <strong>{track.title}</strong>
                                        <span>{track.author}{track.genre && ` · ${track.genre}`}</span>
                                    </div>
                                    <span>{formatDuration(track.duration_seconds)}</span>
                                    <span>{track.play_count} plays</span>
                                </li>
                            ))}
                        </ul>
                    </section>
                ) : (
                    <section className="empty">
                        <div className="empty__stage" aria-hidden="true">
                            <div className="vinyl vinyl--small">
                                <div className="vinyl__label">
                                    <NoteIcon size={20} />
                                </div>
                            </div>
                        </div>
                        <h2 className="empty__title">Your library is empty</h2>
                        <p className="empty__text">Your uploaded tracks will appear here.</p>
                    </section>
                ))}

                <section aria-labelledby="playlists-heading">
                    <h2 id="playlists-heading">Your playlists</h2>
                    <PlaylistsPage />
                </section>

                <section className="tiles" aria-label="What SoundSpace offers">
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
        </div>
    );
}
