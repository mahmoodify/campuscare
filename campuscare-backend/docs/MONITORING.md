# Monitoring and alerting

Layer 5 of CampusCare: the backend watches itself, writes a useful log, and tells the team on Telegram when something is wrong.
It follows the section "Monitoring and Alerting" of the project proposal: **an event or error happens, it is captured, a rule with a
threshold detects the anomaly, and an alert is sent.**

| Part | Technology | Where |
|---|---|---|
| Health and metrics endpoints | Spring Boot Actuator (Micrometer) | `/actuator/health`, `/actuator/info`, `/actuator/metrics` |
| Logs | Logback | `src/main/resources/logback-spring.xml`, files in `logs/` |
| Alerts | Telegram Bot API | `monitoring/` package, `config/MonitoringConfiguration` |
| Outside check for a fully dead backend | small Node script | `monitoring/watchdog.mjs` (project root) |

Telegram is **off by default**. Without it every alert is still written to the log (and to `logs/campuscare-warn.log`), so nothing
breaks when you have no bot yet.

## The five alert rules

The texts are the ones from the proposal table. All thresholds can be changed in `application.yml` (section `campuscare.monitoring`).

| # | Rule (proposal) | Alert text | How it is implemented here |
|---|---|---|---|
| 1 | 5 unhandled server exceptions within 1 minute | `[ALERT] CampusCare Backend: 5 unhandled exceptions in the last minute` | The error handler (`GlobalExceptionHandler`) reports every unexpected exception and every 5xx answer. A 1-minute sliding window counts them. |
| 2 | Health check endpoint fails 3 times in a row | `[ALERT] CampusCare Backend is down since 14:42` | Every 10 s the backend calls its own `GET /actuator/health` over HTTP. The time shown is the time of the **first** failed check. `watchdog.mjs` does the same from outside (see below). |
| 3 | API requests take more than 3 s on average for 5 minutes | `[WARNING] CampusCare API responses are slow (avg 4.2s)` | `RequestLoggingFilter` measures every request. The average of the last 5 minutes must be above 3 s, with at least 5 requests (see "Choices"). `/actuator` calls are not counted. |
| 4 | Connection pool has no free connections for 30 s, or the database health check fails 3 times in a row | `[ALERT] Critical: CampusCare database connection failure (pool exhausted or health check failing)` plus a second line with the cause | HikariCP numbers (active, maximum, waiting) and a real `isValid` round trip to the database, both every 10 s. |
| 5 | More than 10 % of AI calls fail within 10 minutes | `[WARNING] AI Triage service is failing (12% errors)` (or `AI Summary`) | `AiHealth` reports the result of every call to OpenAI. Triage and summary are counted separately. |

Each rule also sends **`[RESOLVED] ...`** once when the problem is over, so the chat shows when to stop worrying.
A problem that lasts is **not** repeated on every check: one message when it starts, one reminder every 30 minutes
(`ALERT_RENOTIFY_MINUTES`) while it lasts, one message when it ends.

### Choices where the proposal leaves room (please read once)

- **"Slow for 5 minutes"** is implemented as: the average duration of all requests in the last 5 minutes is above 3 s. At least 5 requests are needed,
  so one slow request on a quiet system does not alert. Change it with `campuscare.monitoring.slow.*`.
- **"More than 10 %"** means strictly more: 2 failures out of 20 calls is exactly 10 % and does not alert; 3 out of 25 (12 %) does.
  Two small safeguards are added: at least 3 calls and at least 2 failures in the window, so one unlucky call does not alert.
  The minimum of 3 calls is deliberate: the AI circuit breaker (docs/AI.md) stops calling the service after 3 failures in a row,
  so a complete outage (for example a wrong API key) produces exactly 3 recorded calls, and that must be enough to alert.
- **Calls that are skipped** (circuit breaker open, or the demo switch `PUT /system/ai-simulation`) are not calls and are not counted.
  The demo switch therefore does **not** trigger rule 5; use a wrong API key for that (see "Try each alert").
- **The AI alert fades with time:** it resolves when the failures leave the 10-minute window, even if nobody has created a report since.
  The current state of the AI service is always visible in `GET /actuator/health` (component `ai`) and `GET /api/v1/system/status`.
- **Rule 2 and rule 4 overlap on purpose:** if the database goes down, `/actuator/health` answers 503 (so the backend counts as unhealthy)
  and the database rule fires as well. You get both messages; the database one names the cause.
- **An AI problem is not an outage.** The app keeps working without AI (FR-11), so `/actuator/health` reports the status
  `DEGRADED` with HTTP 200, not `DOWN`.

## Telegram setup (5 minutes)

1. In Telegram open **@BotFather**, send `/newbot`, choose a name and a username (ending in `bot`). BotFather answers with the **token**,
   which looks like `123456789:AAH...` (digits, a colon, letters). **The token is a password.** Anyone who has it can post as your bot.
   Never commit it or paste it into a chat. If it leaks, send `/revoke` to BotFather to get a new one.
2. Create a Telegram **group** for the team (or use a channel), and **add the bot** to it. For a channel the bot must be an administrator
   that may post messages.
3. Find the chat id. Send a message in the group that the bot can see (with the default privacy mode a bot only sees commands and mentions, so send
   `/start@your_bot_username`), then in PowerShell:

   ```powershell
   $env:TELEGRAM_BOT_TOKEN = "123456789:AAH..."
   (Invoke-RestMethod "https://api.telegram.org/bot$env:TELEGRAM_BOT_TOKEN/getUpdates").result | ForEach-Object { $_.message.chat.id; $_.channel_post.chat.id }
   ```

   Group ids are negative numbers (supergroups and channels start with `-100`). A public channel can also be addressed as `@channelname`.
   If the list is empty, send another message in the group and run it again (`getUpdates` does not work while a webhook is set for the bot).
4. Start the backend with Telegram on:

   ```powershell
   $env:TELEGRAM_ENABLED = "true"
   $env:TELEGRAM_BOT_TOKEN = "123456789:AAH..."
   $env:TELEGRAM_CHAT_ID = "-1001234567890"
   mvn spring-boot:run
   ```

   If the token or the chat id has the wrong format the application **refuses to start** and says what is wrong (it never prints the token).
5. Check the channel as an administrator (the demo admin is `admin@campus.edu`, see the README for how to get a token):

   ```powershell
   Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/system/test-alert -Headers @{ Authorization = "Bearer $token" }
   ```

   The team chat should show `[TEST] CampusCare alert channel works (sent at 14:42)`. The answer says `channel: telegram, delivered: true`.
   Without Telegram it says `channel: log` and the text is only in the log.

Telegram asks bots to send at most about one message per second to a chat and 20 per minute to a group. The backend keeps a gap of
1.1 seconds between messages, retries once after a `429 Too Many Requests` (waiting the time Telegram asks for, at most 10 s) and once after a network or
server error, and keeps at most 50 messages waiting. If a message cannot be delivered, the log says so; the alert text itself is always in the log.

## The outside watchdog

A backend that is completely down, frozen or out of memory cannot send its own alert. `monitoring/watchdog.mjs` is a separate small program
(Node 18 or newer, no packages; you already have Node for the app) that calls `/actuator/health` every 10 seconds and sends
`[ALERT] CampusCare Backend is down since 14:42 (checked from outside)` after 3 failures in a row, a reminder every 30 minutes, and a `[RESOLVED]` message.
Run it on another computer than the backend if you can; on the same computer it still catches a crashed or frozen backend, but not a switched-off machine.

```powershell
$env:TELEGRAM_BOT_TOKEN = "123456789:AAH..."
$env:TELEGRAM_CHAT_ID = "-1001234567890"
$env:WATCHDOG_URL = "http://localhost:8080/actuator/health"     # the address of the backend
node monitoring/watchdog.mjs --test      # sends one test message and exits
node monitoring/watchdog.mjs             # keeps watching, stop with Ctrl+C
```

Other settings: `WATCHDOG_INTERVAL_SECONDS` (10), `WATCHDOG_FAILURES` (3), `WATCHDOG_TIMEOUT_SECONDS` (3), `WATCHDOG_RENOTIFY_MINUTES` (30),
`WATCHDOG_TIMEZONE` (Asia/Baku). Its tests: `node --test monitoring/watchdog.test.mjs`.

## Actuator endpoints

| Endpoint | Who | What |
|---|---|---|
| `GET /actuator/health` | everyone | `{"status":"UP"}`. Status `DOWN` answers HTTP 503. Used by the watchdog, Docker health checks and load balancers. |
| `GET /actuator/health` with an administrator token | administrators | The same plus the components: `db`, `diskSpace`, `ping`, `ai` (when AI is on, with the circuit breaker state, the last success and the last error). |
| `GET /actuator/health/liveness`, `/readiness` | everyone | Probes for container platforms. |
| `GET /actuator/info` | administrators | App name, build version and time. |
| `GET /actuator/metrics`, `/actuator/metrics/{name}` | administrators | JVM, HTTP (`http.server.requests`), connection pool (`hikaricp.connections.*`) and the project's own counters: `campuscare.alerts` (tags `rule`, `outcome`), `campuscare.server.exceptions`, `campuscare.ai.calls` (tags `service`, `outcome`). |

Nothing else is exposed (`env`, `heapdump`, `loggers` and so on answer 404, even for administrators). Anonymous callers never see component details,
because those can reveal internals (database product, disk size, error messages).
Metrics are not sent to Prometheus or Grafana; the proposal does not ask for it, and the endpoint can be extended later.

## Logs

Console and files, one line per event:

```
2026-12-04 14:42:07.311 INFO  [3f9a1c2e] campuscare.access - POST /api/v1/reports -> 201 in 412 ms
2026-12-04 14:42:07.298 INFO  [3f9a1c2e] c.c.service.ReportService - Triage by AI: HIGH ...
2026-12-04 14:44:50.020 WARN  [-] campuscare.alerts - [ALERT] CampusCare Backend is down since 14:42
```

- **Request id:** every request gets an id (shown in the brackets, `-` outside a request) and returns it in the `X-Request-Id` response header.
  A client may send its own `X-Request-Id` (letters, digits, `.`, `_`, `-`, up to 64 characters; anything else is replaced). To follow one request through the log:

  ```powershell
  Invoke-WebRequest http://localhost:8080/api/v1/reports -Headers @{ "X-Request-Id" = "demo-1"; Authorization = "Bearer $token" } | Out-Null
  Select-String -Path logs\campuscare.log -Pattern "demo-1"
  ```
- **Access log:** method, path, status and duration. The query string, headers and body are never logged. Calls to `/actuator` are logged at DEBUG.
- **Files** (folder `logs/`, or `LOG_DIR`; not used with the `h2` profile): `campuscare.log` (everything, new file every day or at 10 MB, kept 14 days, compressed, at most 300 MB)
  and `campuscare-warn.log` (only WARN and ERROR, which includes every alert; kept 30 days, at most 100 MB).
- **Levels:** `LOGGING_LEVEL_COM_CAMPUSCARE=DEBUG` for more detail. Passwords, JWTs, the OpenAI key and the Telegram token are never logged.

## Configuration

| Variable | Default | Meaning |
|---|---|---|
| `TELEGRAM_ENABLED` | `false` | Send alerts to Telegram (otherwise only to the log) |
| `TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHAT_ID` | empty | From BotFather and `getUpdates`; required when enabled |
| `ALERT_TIMEZONE` | `Asia/Baku` | Time zone of "down since 14:42" |
| `ALERT_RENOTIFY_MINUTES` | `30` | Reminder interval while a problem lasts |
| `ALERT_STARTUP_NOTICE` | `false` | Send `[INFO] CampusCare Backend started` |
| `MONITORING_ENABLED` | `true` | The periodic checks (rules 2, 4 and the time windows). Rules fed by events still work when `false`. |
| `MONITORING_INTERVAL_MS`, `MONITORING_INITIAL_DELAY_MS` | `10000`, `20000` | How often to check, and the pause after start-up |
| `LOG_DIR` | `logs` | Folder of the log files |

Thresholds (`campuscare.monitoring.*` in `application.yml`): `exceptions.threshold` / `.window-seconds`, `health.failures`, `slow.limit-ms` / `.window-seconds` / `.min-requests`,
`database.failures` / `.pool-exhausted-seconds`, `ai.max-error-rate` / `.window-seconds` / `.min-calls` / `.min-failures`.
The database pool is set to 10 connections and a 5 second wait for a free connection (`spring.datasource.hikari.*`), so that a stuck database
fails requests quickly instead of freezing them for 30 seconds.

## Try each alert (demo for the course)

With Telegram on and the database from `docker compose up -d`:

1. **Test alert:** the `POST /api/v1/system/test-alert` call above.
2. **Database + health + exceptions + slow:** `docker compose stop db`, then call any endpoint 5 times (for example log in). Within about 40 seconds the chat shows the
   database alert, `CampusCare Backend is down since ...` and, after the fifth failed request, the exceptions alert. The slow-response warning can follow, because
   each request waits up to 5 seconds for a connection. `docker compose start db` brings the `[RESOLVED]` messages (the pool reconnects by itself).
3. **AI failing:** start with `AI_ENABLED=true` and a wrong key (`OPENAI_API_KEY=sk-wrong`), create 3 reports as a student. Each triage call fails, the reports are saved with
   MEDIUM (FR-11) and the chat shows `AI Triage service is failing (100% errors)`.
4. **Backend dead:** with `watchdog.mjs` running, stop the backend with Ctrl+C. After about 30 seconds the watchdog reports it.

## Known limits

- State (the windows and counters) lives in memory. A restart forgets it, and several backend instances would each alert on their own. One instance is assumed.
- The health rule calls the backend on `127.0.0.1`, so it does not test the firewall, the reverse proxy or the network; the outside watchdog does.
- Detection needs time: health and database 30 to 40 seconds, an exhausted pool 30 to 40 seconds (checked every 10 s).
- Report creation calls the AI inside the request (up to 8 seconds, see docs/AI.md). A slow or failing AI therefore also makes rule 3 more likely to fire.
- Telegram delivery is best effort (one retry, bounded queue). The log is the complete record.
- Not verified here: the Spring wiring, Actuator and Logback configuration were never started (no Maven Central access in the build environment).
  What was run: all rule and Telegram logic against a fake Telegram server (58 tests), the watchdog (11 tests, including a full run against fake servers).
  No message was sent to the real Telegram, because there is no bot token or network here.
