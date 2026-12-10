CREATE TABLE users (
    id uuid PRIMARY KEY,
    email text NOT NULL,
    name text NOT NULL,
    password_hash text NOT NULL,
    created_at timestamptz NOT NULL,
    CONSTRAINT users_email_has_at_sign CHECK (strpos(email, '@') > 0),
    CONSTRAINT users_name_not_blank CHECK (name ~ '[^[:space:]]')
);

CREATE UNIQUE INDEX users_email_lower_uidx ON users (lower(email));

CREATE TABLE sessions (
    token_hash text PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL
);

CREATE INDEX sessions_user_id_idx ON sessions (user_id);

CREATE TABLE tracks (
    id uuid PRIMARY KEY,
    owner_id uuid NOT NULL REFERENCES users (id),
    title varchar(100) NOT NULL,
    author varchar(50) NOT NULL,
    genre varchar(50),
    album_title varchar(50),
    duration_seconds numeric NOT NULL,
    audio_key text NOT NULL UNIQUE,
    cover_key text,
    file_size bigint NOT NULL,
    format varchar(3) NOT NULL,
    play_count integer NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL,
    upload_order bigint GENERATED ALWAYS AS IDENTITY UNIQUE,
    CONSTRAINT tracks_title_not_blank CHECK (title ~ '[^[:space:]]'),
    CONSTRAINT tracks_author_not_blank CHECK (author ~ '[^[:space:]]'),
    CONSTRAINT tracks_duration_valid CHECK (duration_seconds > 0 AND duration_seconds < 'Infinity'::numeric),
    CONSTRAINT tracks_file_size_valid CHECK (file_size BETWEEN 1 AND 50000000),
    CONSTRAINT tracks_format_valid CHECK (format IN ('MP3', 'WAV')),
    CONSTRAINT tracks_play_count_nonnegative CHECK (play_count >= 0)
);

CREATE INDEX tracks_owner_upload_order_idx ON tracks (owner_id, upload_order DESC);

CREATE TABLE playlists (
    id uuid PRIMARY KEY,
    owner_id uuid NOT NULL REFERENCES users (id),
    name varchar(100) NOT NULL,
    cover_key text,
    created_at timestamptz NOT NULL,
    CONSTRAINT playlists_name_not_blank CHECK (name ~ '[^[:space:]]')
);

CREATE INDEX playlists_owner_id_idx ON playlists (owner_id);

CREATE TABLE playlist_tracks (
    playlist_id uuid NOT NULL REFERENCES playlists (id) ON DELETE CASCADE,
    track_id uuid NOT NULL REFERENCES tracks (id) ON DELETE CASCADE,
    position smallint NOT NULL,
    PRIMARY KEY (playlist_id, track_id),
    CONSTRAINT playlist_tracks_position_unique UNIQUE (playlist_id, position)
);

CREATE INDEX playlist_tracks_track_id_idx ON playlist_tracks (track_id);

CREATE TABLE counted_plays (
    track_id uuid NOT NULL REFERENCES tracks (id) ON DELETE CASCADE,
    playback_id uuid NOT NULL,
    event varchar(5) NOT NULL,
    counted_at timestamptz NOT NULL,
    PRIMARY KEY (track_id, playback_id),
    CONSTRAINT counted_plays_event_valid CHECK (event IN ('ended', 'seek'))
);
