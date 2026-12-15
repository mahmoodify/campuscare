# Backend architecture

Layers 2 to 6 of the CampusCare project: Java 17, Spring Boot 3.5, Spring Security with JWT, Spring Data JPA, PostgreSQL with Flyway.

## Layers inside the code

```
web (controllers)  ->  service (rules of the app)  ->  repository (Spring Data JPA)  ->  database
        |                    |
      dto (JSON)       rules (plain Java, no framework)
```

| Package | What is in it |
|---|---|
| `web` | One controller per area, plus `GlobalExceptionHandler` that turns every error into the JSON error envelope. Controllers contain no logic. |
| `service` | `ReportService` (create, edit, withdraw, status workflow, duplicate check, routing), `AuthService`, `AccountService`, `InventoryService`, `BuildingService`, `NotificationService`, `MetricsService`, `SummaryService`, `SystemService`, `PushService`. Role and ownership checks happen here. |
| `ai` | OpenAI client, triage and summary prompts, circuit breaker. No Spring; wired in by `config/AiConfiguration` ([AI.md](AI.md)). |
| `monitoring` | Alert rules (exceptions, health, response time, database, AI), alert center with de-duplication, Telegram sender, request logging filter, AI health indicator. Mostly plain Java, wired in by `config/MonitoringConfiguration` ([MONITORING.md](MONITORING.md)). |
| `rules` | **Pure Java without Spring or JPA**: status workflow, triage rules, sorting, paging, elapsed minutes, dashboard metrics, summary text. Easy to read and unit test. |
| `domain` | JPA entities (`AppUser`, `Building`, `Space`, `InventoryItem`, `Report`, `Notification`, `WeeklySummary`) and enums. |
| `repository` | Spring Data interfaces. Filters of the report list are built with JPA Specifications. |
| `dto` | The JSON shapes of requests and responses (Java records). Entities are never serialized directly. |
| `security` | JWT creation (`JwtService`), the filter chain (`SecurityConfig`), JSON 401 and 403 answers, `CurrentUser`. |
| `config` | `AppConfig` (clock), `DemoDataLoader` (demo accounts and reports on top of the migrated inventory), `AiConfiguration`, `MonitoringConfiguration`, `OpenApiConfig` (Swagger title, the JWT button, the standard error answers; [API_DOCS.md](API_DOCS.md)). |

## Security (FR-02)

1. `POST /auth/login` checks the email and the BCrypt password hash and returns a **JWT signed with HS256**
   (claims: `sub` = user id, `role`, `name`, `iat`, `exp`; valid for 8 hours by default).
2. Spring Security's resource server validates the signature and expiry of the `Authorization: Bearer ...` token on every request.
   The server keeps **no session** (stateless) and CSRF is off because no cookies are used.
3. Rules are enforced twice: administrator-only routes (`/metrics`, `/summaries`, `/system`) in `SecurityConfig`,
   and every role and ownership rule again in the services. The user is **loaded from the database on every request**,
   so a deleted account stops working at once even if its token has not expired.
4. A report that belongs to someone else answers **404, not 403**, so ids cannot be probed.
5. The signing secret comes from `JWT_SECRET` (at least 32 characters, the app refuses to start with a shorter one).
   The default in `application.yml` is for local development only.
6. Login answers are identical for an unknown email and a wrong password, and take about the same time.

Known limits of this layer: there is no login rate limit yet, and a token cannot be revoked before it expires.

## Database

PostgreSQL 16, schema managed by Flyway migrations, Hibernate in `validate` mode. Tables, constraints, views, migrations, backup and the
verification script are described in [DATABASE.md](DATABASE.md). The in-memory H2 database (profile `h2`) remains as a zero-setup
fallback and is what the quick API tests use.

## How the main rules map to the code

| Requirement | Where |
|---|---|
| FR-01 create a report from a preset item | `ReportService.create`, validation in `ReportService.validate` |
| FR-03 route to staff by building | `ReportService.routeTo` -> `UserRepository.findStaffResponsibleFor` |
| FR-04 to FR-06 status workflow and timing | `rules/StatusWorkflow`, `Report.moveTo`, `rules/Elapsed`, `ReportService.updateStatus` |
| FR-07 notify staff | `NotificationService` (stored, polled by the app) and `PushService` (Expo push, off by default) |
| FR-08 dashboard | `rules/MetricsCalculator`, `MetricsService` |
| FR-09 triage | `TriageService` interface: `RuleBasedTriageService` (default) or `AiTriageService` (OpenAI, `AI_ENABLED=true`), see [AI.md](AI.md) |
| FR-10 weekly summary | `SummaryWriter` interface: `TemplateSummaryWriter` (`rules/SummaryComposer`) or `AiSummaryWriter`; `SummaryService` |
| FR-11 accept reports when AI is down | `ReportService.runTriage` catches any triage failure and stores the report with MEDIUM and `aiTriaged = false` |
