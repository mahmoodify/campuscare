# Database guide (PostgreSQL)

Layer 3 of the CampusCare project. The data lives in **PostgreSQL 16**. The tables are created by **Flyway migrations**
(plain SQL files in `src/main/resources/db/migration`), not by the application, so the schema is versioned, reviewable and the same on every machine.

## Quick start

```powershell
docker compose up -d db          # starts PostgreSQL on localhost:5432 (data is kept in a Docker volume)
mvn spring-boot:run              # the app applies the migrations, then loads the demo accounts and reports
```

Look at the data:

```powershell
# a SQL prompt inside the database container
docker compose exec db psql -U campuscare -d campuscare
#   \dt            list tables           \d reports       describe a table
#   \dv            list views            \q               quit

# or a web interface (pgAdmin) at http://localhost:5050  (login: admin@example.com / admin, server "CampusCare", password: campuscare)
docker compose --profile tools up -d
```

Any SQL tool works too (DBeaver, IntelliJ Database tool window, DataGrip): host `localhost`, port `5432`, database `campuscare`,
user `campuscare`, password `campuscare` (JDBC: `jdbc:postgresql://localhost:5432/campuscare`).

Ready-made queries are in [`database/queries.sql`](../database/queries.sql): open reports by urgency, workload per staff member, slowest buildings,
most reported items, and more.

No Docker? Run the app with the in-memory fallback: `mvn spring-boot:run "-Dspring-boot.run.profiles=h2"`. It has the same tables
(generated from the entities) but no views, no database-level checks, and the data disappears when the app stops.

## Tables

```mermaid
erDiagram
    BUILDINGS ||--o{ SPACES : has
    BUILDINGS ||--o{ INVENTORY_ITEMS : contains
    SPACES ||--o{ INVENTORY_ITEMS : "stand in"
    BUILDINGS ||--o{ USER_BUILDINGS : "looked after by"
    USERS ||--o{ USER_BUILDINGS : "staff only"
    USERS ||--o{ REPORTS : "owner_id (reports it)"
    USERS |o--o{ REPORTS : "assigned_to_id (staff only)"
    INVENTORY_ITEMS ||--o{ REPORTS : "is about"
    USERS ||--o{ NOTIFICATIONS : receives
    REPORTS |o--o{ NOTIFICATIONS : "is about"
    WEEKLY_SUMMARIES ||--o{ WEEKLY_SUMMARY_HIGHLIGHTS : lists
```

| Table | Purpose | Notes |
|---|---|---|
| `buildings` | Campus buildings (A, B, C, D, E, L) | Name is unique; `description` is Canteen or Library where that applies |
| `spaces` | A place in a building: the general area of a floor (`Floor 2`), an auditorium, a cafeteria, a coffee shop, later the rooms | `kind` is AREA, ROOM, AUDITORIUM, CAFETERIA or COFFEE_SHOP; `floor_number` can be empty when unknown; every floor has exactly one AREA |
| `users` | Students, staff, administrators | Email unique and lower case, password stored as BCrypt hash, optional Expo push token |
| `user_buildings` | Which buildings a staff member looks after | Only staff accounts can appear here (used to route reports, FR-03) |
| `inventory_items` | Preset items that can be reported (Light, Window, Stairs ...) | One row per kind of item in a place; `safety_critical` drives HIGH priority |
| `reports` | A report that an item is broken or missing | Status, priority, owner, assignee and the three timestamps (FR-04 to FR-06) |
| `notifications` | In-app notifications | New report for staff, status change for students (FR-07) |
| `weekly_summaries`, `weekly_summary_highlights` | Weekly summary and its bullet points | `source` is `AI` or `FALLBACK` (FR-10, FR-11) |

Views for reading (the app does not use them): `v_report_details` (one row per report with item, building, people and
minutes to inspect and resolve), `v_open_reports_by_building`, `v_maintenance_metrics` (the dashboard numbers), `v_inventory` (every item with its building, floor and place).

## Rules the database enforces itself

The services check these too, to give friendly messages. The database is the last line of defence: it also holds when two requests
arrive at the same moment, or when someone edits data with a SQL tool.

| Rule | How |
|---|---|
| One open report per person, item and problem (FR-01) | Partial unique index `uq_reports_one_open_per_owner_item_issue` (only rows with status other than RESOLVED) |
| Status always matches the recorded times (FR-05, FR-06) | `ck_reports_progress`: PENDING has no times, IN_PROGRESS has an inspection time, RESOLVED has both |
| Times are in order | `ck_reports_time_order`: inspection is not before creation, resolution is not before inspection |
| Only staff can be assigned a report or a building | The assignee and `user_buildings` use a foreign key on `(user id, role = STAFF)`; a student cannot be referenced |
| Allowed values | `CHECK` constraints on role, status, priority, issue type, notification type and summary source |
| Notes have 3 to 200 characters | `ck_reports_note_length` |
| An item is in a place of its own building | Composite foreign key `(space_id, building_id)` to `spaces`; the same kind of item only once per place |
| Every floor has exactly one general area; a general area has a floor; place names are unique inside a building | `uq_spaces_one_area_per_floor`, `ck_spaces_area_has_floor`, `uq_spaces_name` |
| Emails are lower case and look like emails; push tokens look like Expo tokens | `CHECK` with a regular expression |
| Summary counts add up | `total_reports = resolved_reports + open_reports`, and the week ends after it starts |
| No accidental data loss | A building, place, item or person with reports or items cannot be deleted. Deleting a report deletes its notifications. Deleting a staff member leaves their reports unassigned |

## Migrations (Flyway)

| File | Content |
|---|---|
| `V1__create_schema.sql` | All tables, constraints, indexes and table comments |
| `V2__initial_inventory.sql` | Three buildings and nine inventory items |
| `V3__reporting_views.sql` | The three views |
| `V4__campus_structure.sql` | The real campus: six buildings, 22 floors, 7 auditoriums/cafeterias/coffee shops and 320 items. Replaces the demo items of V2 (and the demo reports about them), adds `spaces`, drops `inventory_items.location` and re-creates the views with the floor and place |

Flyway runs the files it has not applied yet, in version order, every time the app starts, and records them in the table `flyway_schema_history`.
After that Hibernate runs in `validate` mode: **if the Java entities and the tables disagree, the app refuses to start** and says what is different.

Rules for changing the database:

1. **Never edit a migration that has been applied.** Flyway compares checksums and will stop with a "checksum mismatch" error.
2. To change something, add a new file with the next number, for example `V5__add_rooms.sql`, and update the entity.
3. While developing alone, the quickest way to start over is `docker compose down -v` (deletes the data), then `docker compose up -d db`.

Real buildings, rooms and items: add them with a new migration (or normal `INSERT` statements). To add rooms, insert rows into `spaces` with `kind = 'ROOM'`
and a floor, then the items of those rooms into `inventory_items`; the app shows them automatically (building, floor, place). Microphones are a known kind of item that is not placed yet.
Open the questions of V4: the floors of Building C (assumed 1 and 2) and the floors of the two auditoriums and the two coffee shops (empty for now).
In-memory H2 mode (no Flyway) builds the same data from `CampusCatalog.java`; keep it in step with the migration. Demo people and reports are not part of the migrations:
`DemoDataLoader` adds them on the first start when the `users` table is empty. Set `DEMO_SEED=false` to turn that off.

## Backup and restore

PowerShell's `>` redirection changes the encoding of the file, so create the dump inside the container and copy it out:

```powershell
docker compose exec db pg_dump -U campuscare -d campuscare -Fc -f /tmp/campuscare.dump
docker cp campuscare-db:/tmp/campuscare.dump .\campuscare.dump

# restore (replaces the current content)
docker cp .\campuscare.dump campuscare-db:/tmp/campuscare.dump
docker compose exec db pg_restore -U campuscare -d campuscare --clean --if-exists /tmp/campuscare.dump
```

## Check that the database enforces the rules

[`database/verify_schema.sql`](../database/verify_schema.sql) tries to break every rule above (duplicate open report, a student as assignee,
a status without its time, and so on), checks that PostgreSQL refuses each one, and checks the views against known numbers. It runs
inside a transaction that is rolled back, so it leaves nothing behind:

```powershell
Get-Content database\verify_schema.sql | docker compose exec -T db psql -U campuscare -d campuscare -v ON_ERROR_STOP=1
```

It prints one `PASS` line per check (38 of them) and `All checks passed` at the end. Run it again after every migration.

## Before using real data

- Change the database password (`DB_PASSWORD` in `.env`) and the JWT secret (`JWT_SECRET`); do not publish port 5432 to the network.
- Set `DEMO_SEED=false` and `DEMO_ENABLED=false` so the demo accounts (password `campus123`) and the demo switch do not exist.
- Schedule backups (see above).

## What was and was not verified

Verified against a real PostgreSQL 16 server: the three migrations apply on an empty database; all 38 checks of `verify_schema.sql` pass;
the 14 queries in `database/queries.sql` run and the views give the same numbers as the API's dashboard code; every column the Java
entities map exists in the tables (compared programmatically); `docker-compose.yml` is accepted by Docker Compose.

Not verified (no Maven Central and no Docker daemon in the build environment): Flyway itself running the files at app start, Hibernate's `validate` pass,
the containers starting, and `PostgresApiIntegrationTest` (it repeats the 32 API tests on PostgreSQL when Docker is running).
If the app refuses to start, the error names the table or column to fix.
