# soundspace
SoundSpace - личная аудиотека. Веб-приложение для хранения, организации, поиска и воспроизведения музыки.

## Локальный запуск бэкенда

Установите и запустите Docker Desktop или Docker Engine с плагином Docker Compose. Compose соберёт бэкенд на Java 21 и запустит его вместе с PostgreSQL. Отдельная установка Java, Maven и PostgreSQL для этого способа запуска не нужна.

Из корня репозитория выполните:

```sh
docker compose up --build -d
```

При первом запуске Docker скачает образы из публичного зеркала Amazon ECR, а Maven загрузит зависимости. Когда бэкенд запустится, откройте <http://127.0.0.1:8080/actuator/health>. Поле `"status":"UP"` в ответе означает, что бэкенд работает и видит базу данных.

Логи запуска можно посмотреть командой `docker compose logs backend db`. Flyway проверяет и применяет SQL-миграции из `backend/src/main/resources/db/migration` при старте бэкенда. Миграция `V1__create_database_schema.sql` создаёт начальную схему аудиотеки.

Если порт `8080` занят, создайте в корне файл `.env` со строкой `SOUNDSPACE_PORT=8081`, повторите запуск и откройте <http://127.0.0.1:8081/actuator/health>.

Остановить сервисы можно командой `docker compose down`. Данные PostgreSQL сохраняются в именованном томе `postgres-data`.

## Backend tests

Run the regular backend tests from the repository root with Java 21 and Maven. These tests run without PostgreSQL.

```sh
mvn -B -ntp -f backend/pom.xml test
```

From the repository root, start the isolated database, run the full suite, and stop the test services.

```sh
docker compose -p soundspace-backend-tests -f compose.test.yaml up -d --wait test-db
docker compose -p soundspace-backend-tests -f compose.test.yaml run --rm -T backend-tests
docker compose -p soundspace-backend-tests -f compose.test.yaml down
```

The test database runs on a private network with its own PostgreSQL 17 instance and temporary storage.
The test runner supplies the dedicated credentials and enables the suite with `-Dsoundspace.integration=true`.
An explicit integration run fails during startup if the test database credentials or identity are missing.
Confirm that `PlaylistPostgresTest` reports **5 tests run, 0 skipped** in the Maven output or in `backend/target/surefire-reports`.

## Local frontend startup

The frontend uses React, TypeScript, Vite, and Node.js 24.

Start all application services from the repository root:

```sh
docker compose up --build -d
```

- Frontend: http://127.0.0.1:5173
- Backend health: http://127.0.0.1:8080/actuator/health
- Backend health through Vite proxy: http://127.0.0.1:5173/actuator/health

Node.js and npm are provided by Docker. Local installation is not required.

Changes to files in `frontend/src` and `frontend/public` are reflected automatically during development.

After changing dependencies or configuration, rebuild the frontend:

```sh
docker compose up --build -d frontend
```

To verify the frontend build and code quality:

```sh
docker compose exec frontend npm run build
docker compose exec frontend npm run lint
```

If port 5173 is occupied, set `SOUNDSPACE_FRONTEND_PORT=5174` in the root `.env` file and restart the services.
