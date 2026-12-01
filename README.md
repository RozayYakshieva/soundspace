# SoundSpace

SoundSpace is a personal music library web application for storing, organizing, searching, and playing music.

## Project Overview

The application is designed to let users manage their own music collections and playlists through a responsive web interface.

### Planned Features

- User registration, login, and logout
- Upload and manage personal audio tracks
- Track metadata, including title, artist, genre, album, duration, and cover image
- Create and manage playlists
- Play, pause, seek, and control playback volume
- Automatically play the next track in a playlist
- Track play counts
- Search personal tracks by title or artist
- Responsive navigation for desktop and mobile browsers

## Technology Stack

The planned project stack includes:

- **Frontend:** React, TypeScript, and Vite
- **Backend:** Spring Boot
- **Database:** PostgreSQL
- **Database migrations:** Flyway
- **Local environment:** Docker Compose

## Project Structure and Data Storage

Audio files and cover images are stored in the `media/` volume rather than being exposed as public files. Access to a user's tracks must be checked by the backend before files are delivered.

The database is planned to include the following main entities:

- `users`
- `sessions`
- `tracks`
- `playlists`
- `playlist_tracks`
- `counted_plays`

Database schema changes are managed through Flyway migrations.

## Getting Started

The application setup is being implemented. Run and configuration instructions will be added here when the Docker Compose configuration and application services are ready.

## Development Workflow

The team follows **GitHub Flow**:

1. Keep `main` as the stable branch.
2. Create a separate branch for each task.
3. Make focused commits with clear messages.
4. Push the branch and open a pull request to `main`.
5. Link the pull request to the related GitHub Issue and include the relevant Functional Specification (FS) requirement IDs and High-Level Design (HLD) section references.
6. Request a review from another team member.
7. Merge only after the required approval and after all review conversations are resolved.

Do not commit unfinished work directly to `main`.

## Definition of Done

A task can be moved to **Done** when:

- The implementation satisfies all FS requirements listed in the task.
- The changes are merged into `main` through an approved pull request.
- The project builds and starts successfully.
- Existing functionality continues to work.
- The pull request references the relevant FS requirement IDs and HLD sections.

Team members should take part in both implementation and review.

## Project Management

Development tasks, assignees, and progress are tracked in [GitHub Projects](https://github.com/users/RozayYakshieva/projects/1/views/1).

## Project Status

SoundSpace is under active development as a team project.
