# REST API contract

This backend implements this contract, so the app works with `EXPO_PUBLIC_API_MODE=http` without any change.
It is the Assignment 2 API (`campuscare-api`, `docs/API.md`) plus the endpoints marked **NEW**.
The app's client is `src/api/http.ts`; the shared types are in `src/api/types.ts`.

Base URL: `http://<host>:8080/api/v1`. All bodies are JSON (`Content-Type: application/json`).

## 1. Conventions

**Authentication.** `POST /auth/login` returns a JWT. Every other endpoint needs `Authorization: Bearer <jwt>`.
A missing, invalid or expired token gives `401 UNAUTHORIZED`. The app then signs the user out.

**Success envelope**

```json
{ "success": true, "message": "Reports retrieved successfully.", "data": { }, "meta": { "total": 7, "page": 1, "perPage": 100 } }
```

`meta` is only present on lists. `data` is `null` for `DELETE`.

**Error envelope**

```json
{ "success": false, "error": { "code": "VALIDATION_ERROR", "message": "The request contains invalid or missing fields.",
  "details": [ { "field": "comment", "message": "The note must have at least 3 characters." } ] } }
```

| Status | `code` | When |
|---|---|---|
| 400 | `VALIDATION_ERROR` / `INVALID_JSON` | Invalid or missing fields (list every one in `details`), malformed JSON |
| 401 | `UNAUTHORIZED` / `INVALID_CREDENTIALS` | No or bad token / wrong email or password at login |
| 403 | `FORBIDDEN` | Role not allowed for this endpoint |
| 404 | `NOT_FOUND` | Does not exist **or belongs to someone else** (same answer, so IDs cannot be probed) |
| 409 | `CONFLICT` | Duplicate open report, editing a non-pending report, invalid status transition |
| 500 | `INTERNAL_ERROR` | Unexpected error (no internal details in the message) |

The app shows `message` (and the `details[].message` list) to the user, so write them as plain sentences.

## 2. Objects

**User** `{ id, name, email, role, buildings? }`. `role` is `STUDENT`, `STAFF` or `ADMIN` (the app lowercases it). `buildings` is a list of building names, for staff.

**InventoryItem** `{ id, name, category, building, location, safetyCritical, spaceId, floor, space, spaceType }`.
`location` is the readable place (`"Floor 2"`, `"Cafeteria (floor -1)"`, `"Main auditorium"`); `spaceId`, `floor`, `space` and `spaceType` describe the same place in parts.
`floor` is `null` when the floor is not known. Categories: `furniture`, `electrical`, `lighting`, `structure`, `equipment`, `security`, `climate`.

**Building** `{ id, name, description, floors, spaces }`. `description` is `null` except for Building C (`"Canteen"`) and Building L (`"Library"`). `floors` is the sorted list of floor numbers (`[-1, 1, 2, 3]`; Building C has `[1, 2]`).
`spaces` is the list of places in display order (by floor, the general area of a floor first, places without a floor last).

**Space** `{ id, name, floor, type, label }`. `type` is `AREA` (the general area of a floor, named `"Floor 2"`), `ROOM`, `AUDITORIUM`, `CAFETERIA` or `COFFEE_SHOP`.
`floor` is `null` when it is not known (the two main auditoriums and the two coffee shops, for now). `label` is the name with its floor, for example `"Cafeteria (floor -1)"`.

**Report**

```json
{
  "id": "rep_101",
  "inventoryItem": { "id": "inv_001", "name": "Light", "category": "lighting", "building": "Building A", "location": "Floor 2", "safetyCritical": false,
                     "spaceId": "sp_6", "floor": 2, "space": "Floor 2", "spaceType": "AREA" },
  "issueType": "BROKEN",
  "comment": "Flickers all the time",
  "status": "PENDING",
  "priority": "MEDIUM",
  "aiTriaged": true,
  "ownerId": "user-a", "ownerName": "Aysel Student",
  "assignedTo": "staff-1", "assignedToName": "Farid Maintenance",
  "createdAt": "2026-12-02T07:00:00Z",
  "inspectedAt": null, "resolvedAt": null,
  "minutesToInspect": null, "minutesToResolve": null
}
```

- `status`: `PENDING`, `IN_PROGRESS`, `RESOLVED`. `priority`: `HIGH`, `MEDIUM`, `LOW`. `issueType`: `BROKEN`, `MISSING`.
- `aiTriaged` is `false` when the AI service was unavailable and the default `MEDIUM` was used (FR-11).
- `minutesToInspect` and `minutesToResolve` are whole minutes counted from `createdAt` (FR-05, FR-06).
- `comment` is optional: `null` when empty. When present it must have 3 to 200 characters.
- `ownerName`, `assignedToName`, `aiTriaged` and the `category` and `safetyCritical` fields of `inventoryItem` are **NEW** compared with Assignment 2. The app has defaults if they are missing, but the screens are best with them.

**Notification** **(NEW)** `{ id, type, title, body, reportId, createdAt, read }`. `type` is `NEW_REPORT` or `STATUS_CHANGED`.

**WeeklySummary** **(NEW)**

```json
{ "id": "sum_1", "weekStart": "2026-11-26T12:00:00Z", "weekEnd": "2026-12-02T12:00:00Z", "generatedAt": "2026-12-02T12:00:00Z",
  "source": "AI", "headline": "3 reports this week, 2 resolved and 1 still open.",
  "highlights": ["Building B had the most reports (2).", "..."], "totals": { "reports": 3, "resolved": 2, "open": 1 } }
```

`source` is `AI` or `FALLBACK` (a plain template when the AI service failed).

## 3. Endpoints

| Method and path | Roles | Notes |
|---|---|---|
| `POST /auth/login` **NEW** | public | Body `{ email, password }`. Returns `{ token, user }`. 401 `INVALID_CREDENTIALS` on failure. |
| `GET /me` **NEW** | any | The signed-in user. Used to restore a saved session. |
| `GET /buildings` **NEW** | any | Every building with its floors and places. The report screens use it to offer building, floor and place. Not paged. |
| `GET /inventory-items?building=&space=&perPage=` | any | Preset items for the report screens. `space` is a place id from `GET /buildings`; the app asks for the items of one place at a time. `space` and `building` together must agree, otherwise the list is empty. |
| `GET /reports?status=&priority=&issueType=&sort=&page=&perPage=` | any | Students: own reports. Staff: reports assigned to them. Admin: all. `sort`: `createdAt`, `-createdAt`, `priority`, `-priority` (ties: newest first). Returns `meta`. |
| `GET /reports/{id}` | any | Same visibility rules, else 404. |
| `POST /reports` | student, admin | Body `{ inventoryItemId, issueType, comment? }`. 201 with `Location`. Runs AI triage (falls back to MEDIUM), routes by the item's building, notifies the assigned staff member. 409 if the same owner already has an open report with the same item and issue type. Unknown fields are rejected with 400. |
| `PUT /reports/{id}` | student (own, only `PENDING`), admin | Same body. Changing the item re-triages and re-routes. 409 when a student edits a non-pending report. |
| `DELETE /reports/{id}` | student (own, only `PENDING`), admin | 200 with `data: null`. |
| `PUT /reports/{id}/status` | staff (assigned), admin | Body `{ "status": "IN_PROGRESS" }`. Only the next step is allowed (`PENDING` to `IN_PROGRESS` to `RESOLVED`), else 409. Sets `inspectedAt` or `resolvedAt`, notifies the owner. |
| `GET /metrics/maintenance` | admin | `{ totalReports, byStatus: {PENDING, IN_PROGRESS, RESOLVED}, averageMinutesToInspect, averageMinutesToResolve, openReportsByBuilding: [{ building, open }] }`. Averages are `null` when there is no data. |
| `GET /notifications` **NEW** | any | The caller's notifications, newest first. |
| `PUT /notifications/{id}/read` **NEW** | any | Marks one read. 404 for someone else's. |
| `PUT /notifications/read-all` **NEW** | any | Marks all of the caller's notifications read. |
| `PUT /me/push-token` **NEW** | staff | Body `{ token }`, an Expo push token (`ExponentPushToken[...]`). The backend sends push messages for new reports to the Expo push service. |
| `GET /summaries` **NEW** | admin | Weekly summaries, newest first. |
| `POST /summaries/generate` **NEW** | admin | Creates a summary for the last 7 days now. Returns it (201). |
| `GET /system/status` **NEW** | admin | `{ api: "UP", aiTriage: "UP" or "DOWN" }`. The dashboard shows a warning banner when AI triage is down. |
| `POST /system/test-alert` **NEW** | admin | Sends a test message through the alert channel. Returns `{ channel: "telegram" or "log", delivered }`. See [MONITORING.md](MONITORING.md). |

## 4. Rules the backend must enforce (the app only mirrors them)

1. Role and ownership checks on every request (FR-02). The UI hides actions, but the server decides.
2. Routing: a new report goes to the staff member responsible for the item's building (FR-03).
3. Status moves one step at a time and records its timestamp (FR-04 to FR-06).
4. A new report must be stored even when the AI service fails, with `priority = MEDIUM` and `aiTriaged = false` (FR-11).
5. Priority is decided by the AI service only, never by the client: the client may not send `priority`, `status`, `ownerId` or `assignedTo` on create.
6. CORS must allow the web app's origin during development (for example `http://localhost:8081`).

## 5. Notes on this implementation

- **Ids** are numbers in the database and numeric strings in the API (`"id": "7"`). A non-numeric id in a URL gives 404.
- **`PUT /me/push-token`** is open to every signed-in user (the contract above says staff; this is a superset).
- **`GET /reports`** and **`GET /inventory-items`** return 400 `VALIDATION_ERROR` for an invalid `status`, `priority`, `issueType`, `sort`, `page` or `perPage`. Enum values are case-insensitive. `perPage` defaults to 10 and is limited to 100.
- **Weekly summaries** have `source: "AI"` when the language model wrote the text (`AI_ENABLED=true`) and `"FALLBACK"` when the template was used (AI off, down, or its answer was rejected). The counts in `totals` always come from the database.
- **Triage** is done by the language model when `AI_ENABLED=true`, otherwise by rules (safety item = HIGH, furniture = LOW, otherwise MEDIUM). A safety-critical item is always HIGH. `aiTriaged: true` means "automatic triage succeeded"; `false` means the default MEDIUM was used because it failed (FR-11). `GET /system/status` shows `aiTriage: "DOWN"` during an outage or while the circuit breaker is open. See [AI.md](AI.md).
- **Demo switch for FR-11** (only when `campuscare.demo.enabled=true`, administrators only): `PUT /system/ai-simulation` with `{"down": true}` or `{"down": false}`. While it is down, new reports get `MEDIUM` and `aiTriaged: false`, and `GET /system/status` shows `aiTriage: "DOWN"`.
- **Request id:** every response has an `X-Request-Id` header (a client may send its own); it is also in every log line of that request. CORS exposes it to the browser.
- **Test alert** (administrators only): `POST /system/test-alert` sends a test message through the alert channel and answers `{"channel": "telegram" | "log", "delivered": true | false}`. With Telegram off, the channel is `log`.
- **Actuator** (not part of `/api/v1`): `GET /actuator/health` is public and shows only the status (`UP`, `DEGRADED` = works without AI, both HTTP 200; `DOWN` = HTTP 503); the components are for administrators. `/actuator/info` and `/actuator/metrics` are administrators only. See [MONITORING.md](MONITORING.md).
- **Unknown JSON fields** in a request body are rejected with 400 `INVALID_JSON`.
- **Other errors**: 404 `NOT_FOUND` for an unknown path, 405 `METHOD_NOT_ALLOWED`, 415 `UNSUPPORTED_MEDIA_TYPE`, 500 `INTERNAL_ERROR` (never with internal details).
- **Editing a report** into a combination the same person already has open is a 409 (`CONFLICT`), like creating a duplicate.
