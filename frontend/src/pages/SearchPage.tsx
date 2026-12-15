import { useEffect, useRef, useState, type FormEvent } from "react";
import { searchTracks, type Track } from "../api";
import type { Notice } from "../auth-context";
import { NoticeBanner } from "../components/NoticeBanner";
import { usePlayer } from "../PlayerContext";
import { PauseIcon, PlayIcon, SearchIcon, SpinnerIcon } from "../icons";

const SEARCH_DEBOUNCE_MS = 250;
// Exact string required by issue #58 acceptance criteria.
const NO_RESULTS_MESSAGE = "Треки не найдены";

function formatDuration(seconds: number): string {
    if (!Number.isFinite(seconds)) return "0:00";
    const total = Math.floor(seconds);
    const m = Math.floor(total / 60);
    const s = total % 60;
    return `${m}:${s.toString().padStart(2, "0")}`;
}

export default function SearchPage() {
    const { playTrack, currentTrack, isPlaying } = usePlayer();
    const [query, setQuery] = useState("");
    const [results, setResults] = useState<Track[] | null>(null);
    const [loading, setLoading] = useState(false);
    const [notice, setNotice] = useState<Notice | null>(null);
    const [submitTick, setSubmitTick] = useState(0);
    const headingRef = useRef<HTMLHeadingElement>(null);
    const immediateRef = useRef(false);

    useEffect(() => {
        headingRef.current?.focus();
    }, []);

    // The effect only schedules async work: every setState below runs inside a
    // timer/promise callback, never synchronously in the effect body.
    useEffect(() => {
        const needle = query.trim();
        if (!needle) return;

        const controller = new AbortController();
        let cancelled = false;
        const delay = immediateRef.current ? 0 : SEARCH_DEBOUNCE_MS;
        immediateRef.current = false;

        const timer = window.setTimeout(() => {
            if (cancelled) return;
            setLoading(true);
            searchTracks(needle, controller.signal)
                .then((tracks) => {
                    if (!cancelled) setResults(tracks);
                })
                .catch((error: unknown) => {
                    if (cancelled || controller.signal.aborted) return;
                    setResults(null);
                    setNotice({
                        kind: "danger",
                        text: error instanceof Error && error.message
                            ? error.message
                            : "Search request failed. Please try again.",
                    });
                })
                .finally(() => setLoading(false));
        }, delay);

        return () => {
            cancelled = true;
            controller.abort();
            window.clearTimeout(timer);
        };
    }, [query, submitTick]);

    function handleQueryChange(value: string) {
        setQuery(value);
        setNotice(null); // user-driven reset belongs in the event handler
    }

    function handleSubmit(event: FormEvent) {
        event.preventDefault();
        if (!query.trim()) return;
        setNotice(null);
        immediateRef.current = true;
        setSubmitTick((tick) => tick + 1); // re-runs the effect with 0ms delay
    }

    const trimmed = query.trim();

    return (
        <div className="search-page">
            <h1 className="search-page__title" tabIndex={-1} ref={headingRef}>Search</h1>
            <p className="search-page__hint">Find tracks in your library by title or author. Case doesn't matter.</p>

            <form className="search-page__form" role="search" onSubmit={handleSubmit}>
                <div className="search-page__field-wrap">
                    <label className="search-page__label" htmlFor="search-input">Title or author</label>
                    <div className="search-page__field">
                        <span className="search-page__icon" aria-hidden="true"><SearchIcon size={18} /></span>
                        <input
                            id="search-input"
                            className="search-page__input"
                            type="search"
                            autoComplete="off"
                            placeholder="e.g. night or Daft"
                            value={query}
                            onChange={(e) => handleQueryChange(e.target.value)}
                        />
                        {loading && (
                            <span className="search-page__spinner" aria-hidden="true"><SpinnerIcon size={18} /></span>
                        )}
                    </div>
                </div>
                <button type="submit" className="btn btn--primary search-page__submit" disabled={!trimmed || loading}>
                    <SearchIcon size={18} /> Search
                </button>
            </form>

            {notice && <NoticeBanner notice={notice} onDismiss={() => setNotice(null)} />}

            <section aria-label="Search results">
                {!trimmed && !loading && (
                    <p className="search-page__idle">Start typing to search your personal library.</p>
                )}
                {loading && (
                    <div className="search-page__loading" role="status">
                        <SpinnerIcon size={20} /> Searching…
                    </div>
                )}
                {!loading && trimmed && results !== null && (
                    results.length === 0 ? (
                        <p className="search-page__empty" role="status">{NO_RESULTS_MESSAGE}</p>
                    ) : (
                        <>
                            <p className="search-page__count">
                                {results.length} {results.length === 1 ? "track" : "tracks"} found
                            </p>
                            <ul className="track-list">
                                {results.map((track) => {
                                    const isThisPlaying = currentTrack?.id === track.id && isPlaying;
                                    return (
                                        <li key={track.id} className="track-card">
                                            <button
                                                type="button"
                                                className="player__btn"
                                                style={{ width: "36px", height: "36px" }}
                                                onClick={() => playTrack(track, results)}
                                                aria-label={isThisPlaying ? "Pause" : "Play"}
                                            >
                                                {isThisPlaying ? <PauseIcon size={18} /> : <PlayIcon size={18} />}
                                            </button>
                                            <div style={{ minWidth: 0 }}>
                                                <div style={{ fontWeight: 600, fontSize: "15px", whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>
                                                    {track.title}
                                                </div>
                                                <div style={{ color: "var(--muted)", fontSize: "13px" }}>{track.author}</div>
                                            </div>
                                            <div style={{ color: "var(--faint)", fontSize: "13px", fontVariantNumeric: "tabular-nums", minWidth: "40px", textAlign: "right" }}>
                                                {formatDuration(track.duration_seconds)}
                                            </div>
                                            <div style={{ color: "var(--faint)", fontSize: "13px", display: "flex", alignItems: "center", gap: "4px", minWidth: "30px" }}>
                                                <PlayIcon size={14} /> {track.play_count}
                                            </div>
                                        </li>
                                    );
                                })}
                            </ul>
                        </>
                    )
                )}
            </section>
        </div>
    );
}