# CampusCare Backend (Spring Boot 3, Spring Security, JWT)

REST API for **CampusCare: University Inventory & Maintenance Reporting System**
(CSCI 3509 Intro to Software Engineering, Team 13: Mahmud Aliyev and Kamal Mustafayev).

This is **layers 2 to 6 of 6** (backend, database, AI service, monitoring and alerting, and the other tools: Docker, Swagger, GitHub). It implements the API that the Expo app already speaks
([docs/API_CONTRACT.md](docs/API_CONTRACT.md)): login with JWT, reports, routing to staff by building, status workflow with timings,
notifications, dashboard numbers and weekly summaries. How it is built: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

**Database:** PostgreSQL 16 in Docker. The tables, constraints, indexes and views are created by Flyway migrations; see [docs/DATABASE.md](docs/DATABASE.md).
**AI:** report triage and weekly summaries can use OpenAI (`AI_ENABLED=true`, off by default); see [docs/AI.md](docs/AI.md).
Without it the built-in rules and template are used. **Note:** `gpt-4o-mini` is retired by OpenAI on 14 January 2027, see the warning in that file.
**Docker, Swagger, GitHub:** `docker compose --profile app up -d --build` runs the database and the backend in containers ([docs/DOCKER.md](docs/DOCKER.md));
Swagger UI at `http://localhost:8080/swagger-ui.html` documents and tries every endpoint ([docs/API_DOCS.md](docs/API_DOCS.md));
CI, templates and the steps to put the project on GitHub are in [docs/GITHUB.md](docs/GITHUB.md).
**Monitoring:** Actuator health and metrics, Logback log files with request ids, and the five alert rules of the proposal with Telegram
(`TELEGRAM_ENABLED=true`, off by default); see [docs/MONITORING.md](docs/MONITORING.md).

## Requirements

- **JDK 17 or newer** (21 recommended)
- **Maven 3.9 or newer**, or an IDE that includes it (IntelliJ IDEA does)
- **Docker Desktop** for the PostgreSQL database (or skip it and use the H2 fallback, see below)

Windows (PowerShell), if you do not have them yet:

```powershell
winget install EclipseAdoptium.Temurin.21.JDK
winget install Apache.Maven
winget install Docker.DockerDesktop
# close and reopen PowerShell, then check:
java -version
mvn -version
```

## Run it

```powershell
cd campuscare-backend
docker compose up -d db          # PostgreSQL on localhost:5432
mvn spring-boot:run              # creates the tables, loads the demo data, starts the API
```

The API is now on `http://localhost:8080/api/v1`. The first start downloads dependencies and takes a few minutes.
Stop it with `Ctrl+C`; the data stays in PostgreSQL. Without Docker, use the in-memory fallback (data is lost on stop):
`mvn spring-boot:run "-Dspring-boot.run.profiles=h2"`.

```powershell
mvn test        # rule, AI and monitoring unit tests, 36 API tests + 6 AI + 11 monitoring + 9 Swagger tests on H2 (+ the 36 on PostgreSQL when Docker is running)
mvn package     # builds target/campuscare-backend-0.1.0.jar
java -jar target/campuscare-backend-0.1.0.jar
```

Look at the tables: `docker compose exec db psql -U campuscare -d campuscare`, or pgAdmin in the browser with
`docker compose --profile tools up -d` (http://localhost:5050). Example queries: `database/queries.sql`.

In IntelliJ: open the folder as a Maven project and run `CampusCareApplication`.

**Everything in Docker** (no Java or Maven needed; details in [docs/DOCKER.md](docs/DOCKER.md)):

```powershell
Copy-Item .env.example .env      # set JWT_SECRET in it
docker compose --profile app up -d --build
```

**API documentation:** open `http://localhost:8080/swagger-ui.html`, sign in with `POST /api/v1/auth/login`, click **Authorize** and paste the token ([docs/API_DOCS.md](docs/API_DOCS.md)).

## Demo accounts

Loaded automatically. Password for all of them: `campus123`.

| Email | Role | Notes |
|---|---|---|
| `student.a@campus.edu` | Student | 3 reports |
| `student.b@campus.edu` | Student | 4 reports |
| `staff.1@campus.edu` | Maintenance staff | Buildings A and B |
| `staff.2@campus.edu` | Maintenance staff | Building C |
| `staff.3@campus.edu` | Maintenance staff | Buildings D, E and L |
| `admin@campus.edu` | Administrator | Dashboard, summaries, system status |

## Try it in PowerShell

```powershell
$api = "http://localhost:8080/api/v1"

# 1. Sign in and keep the token
$login = Invoke-RestMethod -Method Post -Uri "$api/auth/login" -ContentType "application/json" `
  -Body '{"email":"student.a@campus.edu","password":"campus123"}'
$h = @{ Authorization = "Bearer $($login.data.token)" }

# 2. My reports
Invoke-RestMethod -Uri "$api/reports" -Headers $h | ConvertTo-Json -Depth 6

# 3. Report a broken emergency exit sign (item 2): it becomes HIGH priority and goes to Farid
Invoke-RestMethod -Method Post -Uri "$api/reports" -Headers $h -ContentType "application/json" `
  -Body '{"inventoryItemId":"2","issueType":"BROKEN"}' | ConvertTo-Json -Depth 6
```

`Invoke-RestMethod` throws on 4xx answers (that is how PowerShell works); the error text includes the JSON body.
To see an error nicely: `try { ... } catch { $_.ErrorDetails.Message }`.

Demo switch for the AI-outage requirement (FR-11), as the administrator:

```powershell
$admin = Invoke-RestMethod -Method Post -Uri "$api/auth/login" -ContentType "application/json" `
  -Body '{"email":"admin@campus.edu","password":"campus123"}'
$ha = @{ Authorization = "Bearer $($admin.data.token)" }
Invoke-RestMethod -Method Put -Uri "$api/system/ai-simulation" -Headers $ha -ContentType "application/json" -Body '{"down":true}'
# new reports are now stored with MEDIUM priority and aiTriaged = false. Switch back with {"down":false}
```

## Use it with the app

In the frontend project, set `.env`:

```
EXPO_PUBLIC_API_MODE=http
EXPO_PUBLIC_API_URL=http://localhost:8080/api/v1
```

Use `http://10.0.2.2:8080/api/v1` on the Android emulator, and `http://<your computer's IP>:8080/api/v1` on a real phone
(allow port 8080 in the Windows firewall when asked). The web version of the app works from `http://localhost:<port>` out of the box (CORS).
Restart `npx expo start --clear` after changing `.env`.

## Configuration

Everything is in `src/main/resources/application.yml` and can be overridden with environment variables:

| Variable | Default | Meaning |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/campuscare` | Database address |
| `DB_USER`, `DB_PASSWORD` | `campuscare`, `campuscare` | Database login (the same `DB_PASSWORD` is used by `docker-compose.yml`) |
| `JWT_SECRET` | development value | Signing key, at least 32 characters. **Set your own outside local development.** |
| `JWT_TTL_MINUTES` | `480` | How long a login lasts |
| `SERVER_PORT` | `8080` | Port |
| `CORS_ORIGINS` | `http://localhost:*,http://127.0.0.1:*` | Origins allowed for the web app |
| `DEMO_SEED` | `true` | Load the demo accounts and reports when the users table is empty |
| `DEMO_ENABLED` | `true` | Enable the AI-outage demo switch |
| `PUSH_ENABLED` | `false` | Send Expo push messages for new reports |
| `AI_ENABLED` | `false` | Use OpenAI for triage and weekly summaries (needs `OPENAI_API_KEY`) |
| `OPENAI_API_KEY`, `OPENAI_MODEL` | empty, `gpt-4o-mini` | Key and model; more settings in [docs/AI.md](docs/AI.md) |
| `TELEGRAM_ENABLED` | `false` | Send alerts to Telegram (otherwise they are only written to the log) |
| `TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHAT_ID` | empty | Bot token from @BotFather and the chat id; more settings in [docs/MONITORING.md](docs/MONITORING.md) |
| `LOG_DIR` | `logs` | Folder of the log files |
| `DOCS_ENABLED` | `true` | Swagger UI and `/v3/api-docs`; set `false` on a public server |

PowerShell example: `$env:JWT_SECRET = "a-long-random-secret-with-at-least-32-characters"; mvn spring-boot:run`

## Turn on the AI (optional)

```powershell
$env:AI_ENABLED = "true"
$env:OPENAI_API_KEY = "sk-..."
mvn spring-boot:run
```

Then create a report as a student: the log shows `Triage by AI: ...` and the report has `aiTriaged: true`.
Use the demo switch above to see the fallback (FR-11). Details, privacy and cost: [docs/AI.md](docs/AI.md).

## Monitoring and Telegram alerts (optional)

Health: `http://localhost:8080/actuator/health` (public, status only; administrators see the components). Logs: console and `logs/campuscare.log`.
To get alerts in a Telegram group (setup in [docs/MONITORING.md](docs/MONITORING.md)):

```powershell
$env:TELEGRAM_ENABLED = "true"
$env:TELEGRAM_BOT_TOKEN = "123456789:AAH..."
$env:TELEGRAM_CHAT_ID = "-1001234567890"
mvn spring-boot:run
# as the administrator: send a test message
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/system/test-alert -Headers @{ Authorization = "Bearer $token" }
```

A backend that is fully down cannot report itself: run `node monitoring/watchdog.mjs` (separate small program, Node only) next to it.

## What was and was not verified

- **Verified here:**
  - The framework-free rules (status workflow, triage, sorting, paging, dashboard numbers, summary text): compiled, 24 unit tests pass.
  - The AI core (OpenAI client, triage, summary, circuit breaker, number guard): compiled, 43 unit tests pass against a fake OpenAI server
    (request shape, every failure type, retries, timeouts, safety floor, prompt injection). **No real OpenAI call was made** (no key or network here).
  - Monitoring: the five alert rules (exact alert texts of the proposal, thresholds, resolved messages, no repeat spam), the alert center, and the Telegram sender
    (request shape, 429/5xx retry, timeouts, token never in output) are compiled and covered by 58 unit tests against a fake Telegram server; the outside
    watchdog has 11 tests including a full run against fake servers. **No message was sent to the real Telegram** (no bot token or network here).
  - The Swagger, Docker and GitHub files: `docker-compose.yml` checked with `docker compose config` (all profiles, with and without a `.env`),
    the workflow, Dependabot and Compose YAML parsed, every Swagger text compared with the code. **The Docker image was never built, the workflows never ran,
    and the Swagger page was never started** (no Docker daemon, GitHub or Maven Central access here).
  - The database: migrations V1 to V4 applied on a real PostgreSQL 16 (also on top of a database that already had the old demo data), 50 rule checks pass (`database/verify_schema.sql`),
    the example queries run, and every column mapped by the entities exists in the tables.
  - `docker-compose.yml` is accepted by Docker Compose.
- **Not verified here:** the build environment had no access to Maven Central and no running Docker, so the **Spring code was never compiled or run**,
  Flyway and Hibernate's schema check never ran, the Actuator, Logback and Springdoc configuration was never loaded, and the 36 API tests (`ApiIntegrationTest`, and `PostgresApiIntegrationTest` on PostgreSQL) were never executed.
  A source-level check found no syntax errors and no references to missing classes or methods of this project, but your first `mvn test`
  is the first real build. If something fails, send the output and it will be fixed.

## What is left

All six layers are delivered. What remains is the frontend change round at the end of the project (extra buildings, options and so on), and then a real
run of everything on your computer: `mvn test`, `docker compose --profile app up -d --build`, a Telegram message, one real OpenAI call.
