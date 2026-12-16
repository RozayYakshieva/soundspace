# SoundSpace

SoundSpace is a personal music library that runs in your browser. Upload MP3 and WAV tracks, search by title or artist, organize your music in playlists, and listen with the built-in player.

The web client in `frontend/` uses React, TypeScript, and Vite. It builds and runs on Node.js 24. The backend in `backend/` uses Java 21 and Spring Boot. PostgreSQL 17 stores application data. Audio files and cover images are stored in a separate Docker volume.

## Local setup

Install and start Docker Desktop or Docker Engine with the Docker Compose plugin. Run the following command from the repository root.

```sh
docker compose up --build -d
```

Compose builds and starts the web client, backend, and PostgreSQL. On the first run, Docker pulls the base images, and Maven and npm download dependencies. Flyway applies the migrations in `backend/src/main/resources/db/migration`.

| Page | Address |
| --- | --- |
| Application | <http://127.0.0.1:5173> |
| Backend health check | <http://127.0.0.1:8080/actuator/health> |
| Backend health check through the Vite proxy | <http://127.0.0.1:5173/actuator/health> |

The backend is ready when the health check reports `"status":"UP"`. For a quick manual check, create an account, sign in, upload a track, and play it. Then find the track by title and add it to a playlist.

To start only the backend and PostgreSQL, run the following command.

```sh
docker compose up --build -d backend
```

### Port configuration

If the default ports are in use, set new ones in the `.env` file at the repository root. For example, use port `8081` for the backend and `5174` for the web client.

```dotenv
SOUNDSPACE_PORT=8081
SOUNDSPACE_FRONTEND_PORT=5174
```

Restart the services and update the ports in the addresses above.

### Logs and shutdown

Run the following commands to view the logs and stop the services.

```sh
docker compose logs frontend backend db
docker compose down
```

After shutdown, PostgreSQL data stays in the `postgres-data` volume. Audio files and cover images stay in the `media-data` volume.

## Tests and checks

### Backend tests

The standard test suite requires Java 21 and Maven. Run the following command from the repository root.

```sh
mvn -B -ntp -f backend/pom.xml test
```

To run the full suite, including integration tests, start the isolated PostgreSQL 17 test environment.

```sh
docker compose -p soundspace-backend-tests -f compose.test.yaml up -d --wait test-db
docker compose -p soundspace-backend-tests -f compose.test.yaml run --rm -T backend-tests
docker compose -p soundspace-backend-tests -f compose.test.yaml down
```

Check the Maven output or the reports in `backend/target/surefire-reports` to confirm that all integration tests ran without failures, errors, or skips.

### Frontend build and lint

Run these commands while the `frontend` service is running.

```sh
docker compose exec frontend npm run build
docker compose exec frontend npm run lint
```

Changes in `frontend/src` and `frontend/public` take effect during development. Rebuild the service after changing dependencies or configuration.

```sh
docker compose up --build -d frontend
```

## Team development

### GitHub Flow

The project follows GitHub Flow. `main` is the default branch. Direct commits to `main` are prohibited.

We track tasks on the [GitHub Projects board](https://github.com/users/RozayYakshieva/projects/1).

1. Pick a task from the board and create a working branch from the latest `main`.
2. Make your changes on the working branch and open a pull request targeting `main`. List the relevant functional specification (FS) requirements and high-level design (HLD) sections in the description. If the PR completes an issue, add `Closes #N` with the issue number.
3. Request a review from another team member and address the feedback. Every change reaches `main` through a pull request approved by another team member. Each team member contributes as both an author and a reviewer.

### Definition of Done

A task moves to Done when all of the following conditions are met.

- The changes have been merged into `main` through an approved pull request.
- All FS requirements listed in the task are met.
- The project builds and the application starts.
- Existing functionality continues to work.
