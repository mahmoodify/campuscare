# Running CampusCare with Docker

Everything can run in containers: the database, the backend and (optionally) the outside watchdog. You need **Docker Desktop** (Windows) or Docker Engine 23 or newer with the Compose plugin. Java and Maven are **not** needed for this way of running it; they are inside the build.

| Service | Profile | What it is | Start it with |
|---|---|---|---|
| `db` | (always) | PostgreSQL 16, data in the volume `campuscare-pgdata` | `docker compose up -d db` |
| `backend` | `app` | The Spring Boot API from the `Dockerfile`, on http://localhost:8080 | `docker compose --profile app up -d --build` |
| `watchdog` | `watchdog` | `monitoring/watchdog.mjs`: Telegram alert when the backend is down ([MONITORING.md](MONITORING.md)) | add `--profile watchdog` |
| `pgadmin` | `tools` | A web page to browse the tables, http://localhost:5050 ([DATABASE.md](DATABASE.md)) | add `--profile tools` |

For daily development you can still run only the database (`docker compose up -d db`) and the backend with `mvn spring-boot:run`, as described in the README.

## Quick start

```powershell
Copy-Item .env.example .env          # then open .env and set at least JWT_SECRET (see below)
docker compose --profile app up -d --build
docker compose ps                    # the backend shows "healthy" after about a minute
Invoke-RestMethod http://localhost:8080/actuator/health
```

Then open **http://localhost:8080/swagger-ui.html** to try the API ([API_DOCS.md](API_DOCS.md)), or point the Expo app to the address of this computer (README, "Use it with the app").
The first build downloads the Java libraries and takes a few minutes; the next builds reuse them and are much faster.

Demo accounts and data are created on the first start (`DEMO_SEED=true`, see the README). Stop with `docker compose --profile app down` (the data stays), or `docker compose down -v` to delete the database as well.

## The settings (.env)

Compose reads the file `.env` next to `docker-compose.yml`: it fills the variables of the compose file, **and every line of it is also passed to the backend and watchdog containers**.
So all variables of the README, [AI.md](AI.md) and [MONITORING.md](MONITORING.md) work in `.env` too, for example:

```
JWT_SECRET=a-long-random-text-of-at-least-32-characters
AI_ENABLED=true
OPENAI_API_KEY=sk-...
TELEGRAM_ENABLED=true
TELEGRAM_BOT_TOKEN=123456789:AAH...
TELEGRAM_CHAT_ID=-1001234567890
```

Three values are fixed by the compose file, because inside Docker they are different from your computer: `DB_URL` (the database is called `db`), `SERVER_PORT` (always 8080 inside; change the port on your side with `SERVER_PORT=9090` in `.env`) and `DB_PASSWORD` (the same value is used by the database and the backend).
After changing `.env`, apply it with `docker compose --profile app up -d` (the containers are recreated; no rebuild is needed).

## Everyday commands

```powershell
docker compose --profile app logs -f backend           # follow the log (Ctrl+C stops following, not the app)
docker compose --profile app up -d --build             # rebuild and restart after you changed the code
docker compose --profile app restart backend
docker compose exec db psql -U campuscare -d campuscare   # SQL prompt (database/queries.sql has examples)
docker compose cp backend:/app/logs ./logs-from-container # copy the log files out (see MONITORING.md)
docker compose --profile app down                      # stop and remove the containers, keep the data
docker compose down -v                                 # ... and delete the database and the logs
```

The log files are in the volume `campuscare-logs` (`/app/logs` inside); the same lines also go to `docker compose logs`.

## What the image does

- **Two stages:** the first (Maven + JDK 17) compiles the application, the second (small Java 17 runtime on Alpine) only runs the jar. The tests are not run during the build; they run with `mvn test` and in GitHub Actions.
- **Not as root:** the application runs as its own user and can write only to `/app/logs`.
- **Health check:** Docker marks the container `healthy` when `GET /actuator/health` answers 200 (UP, or DEGRADED when only the AI is down). `restart: unless-stopped` brings it back after a crash or a reboot.
- **Memory:** the JVM may use 75 % of the memory that Docker gives the container (`JAVA_OPTS`), and the container stops if the JVM runs out of memory, so the restart policy can start it again.
- **Clean stop:** `docker stop` reaches Java directly (`exec`), so the application shuts down properly.
- **Only `pom.xml` and `src/`** are sent to the build (`.dockerignore`), so no `.env`, log file or secret can end up in an image.

## Before you put it on a real server

- Set your own **`JWT_SECRET`**. Without it the public development secret from the source code is used, and anyone could create valid tokens.
- Set `DEMO_SEED=false` and `DEMO_ENABLED=false` (no demo accounts with the password `campus123`, no AI-outage switch), and think about `DOCS_ENABLED=false`.
- Change the database password (`DB_PASSWORD` in `.env`, before the first start: the password is stored inside the database volume the first time, later changes need `docker compose down -v` or an `ALTER USER`).
- Remove the `ports:` of the `db` service in `docker-compose.yml` if the database should only be reachable by the backend.
- The backend speaks plain HTTP. Put a reverse proxy with HTTPS (Caddy, Nginx, a cloud load balancer) in front of it and set `CORS_ORIGINS` to the address of your web app.
- Keep `.env` out of Git (it is in `.gitignore`).

## If something goes wrong

| Symptom | Likely cause and fix |
|---|---|
| `port is already allocated` | Something uses 8080, 5432 or 5050. Change `SERVER_PORT`, `DB_PORT` or `PGADMIN_PORT` in `.env`. |
| Backend keeps restarting, log says `password authentication failed` | The database volume was created with another `DB_PASSWORD`. Either use the old password or delete the volume: `docker compose down -v`. |
| Backend `unhealthy` | `docker compose --profile app logs backend`: usually the database is not reachable or a setting in `.env` is wrong (a wrong Telegram token or an AI key without `AI_ENABLED` is reported at the start). |
| Build fails while downloading | No internet, or a proxy. Retry; Docker Desktop has proxy settings. |
| `env file .env not found` | Only on old Compose versions. Create an empty `.env` (`Copy-Item .env.example .env`). |
| Strange characters or `bad interpreter` errors | Files got Windows line endings. The repository has a `.gitattributes` that prevents this; run `git add --renormalize .`. |

## What was verified

`docker-compose.yml` was checked with `docker compose config` (all profiles, with and without a `.env` file: the values of `.env` reach the backend container, and the fixed values win).
**The image was never built and no container was started**, because the environment where this was written has no Docker daemon. The Dockerfile uses standard images and commands (`maven:3.9-eclipse-temurin-17`, `eclipse-temurin:17-jre-alpine`), but your first `docker compose --profile app up -d --build` is the first real build. If it fails, send the output.
