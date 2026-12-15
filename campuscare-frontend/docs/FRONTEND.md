# Frontend design notes

Layer 1 of the CampusCare project: the React Native (Expo) app. This document explains how it is built and how it covers the
functional requirements of the project proposal.

## Architecture in one picture

```
Screens (src/screens)  ->  useApi()  ->  ApiClient interface (src/api/client.ts)
                                              |                      |
                                     MockApiClient               HttpApiClient
                                (in-memory demo data)         (REST + JWT, src/api/http.ts)
                                  used now                       used after the backend exists
```

- **Screens never know which backend they talk to.** They call methods such as `api.listReports()` or `api.updateStatus()`.
  `EXPO_PUBLIC_API_MODE` (`mock` or `http`) decides which implementation is created in `src/config.ts`.
- **The mock backend applies the real rules** (authentication, roles, ownership, validation, duplicate detection, status workflow,
  routing by building, mock AI triage with fallback). That is why the UI shows realistic errors (401, 403, 404, 409, 400) now, and why
  the mock is also the executable specification the backend can be compared with.
- **Routing:** Expo Router (file-based). `app/` only maps URLs to screens in `src/screens/`. Role folders (`student`, `staff`, `admin`)
  each have a `_layout.tsx` with a role guard (`RequireAuth`) and a bottom tab bar (`RoleTabs`).
- **Data loading:** `useQuery` loads when a screen opens, supports pull-to-refresh, and quietly reloads when you come back to a screen
  (for example after editing a report), so lists are never stale.
- **State:** React context only (`AuthContext`, `NotificationsContext`). No state library is needed at this size.
- **Styling:** plain React Native styles with a small theme (`src/theme`): light and dark mode, one spacing and radius scale,
  content centred and limited to 760 px on tablets and the web.

## Requirement traceability

| ID | Requirement (short) | Where it is in the UI |
|---|---|---|
| FR-01 | Pick an item and an issue without typing | `NewReportScreen`: step 1 building tiles, then the floor and the place (floor area, cafeteria, auditorium, coffee shop), step 2 item tiles with icons, step 3 **Broken / Missing** tiles. The only text field is an optional note, hidden behind "Add a note". |
| FR-02 | Authenticate and restrict by role | `LoginScreen`, JWT stored in the OS secure storage (`auth/storage.ts`), `RequireAuth` guards on every role area, role-specific tabs. The backend enforces the same rules. |
| FR-03 | Route reports to staff by location | Result of creating a report shows who was assigned. Staff only see reports of their buildings (`StaffTasksScreen`). Routing itself is done by the backend (mock: `routeToStaff`). |
| FR-04 | Staff update the status | **Start inspection** and **Mark as resolved** buttons in `StaffTasksScreen` and `ReportDetailScreen`. Only the next step is offered (pending, in progress, resolved). |
| FR-05 | Record time to inspection | Timeline on `ReportDetailScreen` shows "Inspection started ... X after the report". |
| FR-06 | Record time to resolution | Same timeline: "Resolved ... X after the report". |
| FR-07 | Notify staff of new reports | `NotificationsContext` polls for new notifications, shows a badge on the **Alerts** tab and a local notification on devices. For real push the app registers its Expo push token with the backend (`PUT /me/push-token`). |
| FR-08 | Admin dashboard | `AdminDashboardScreen`: average time to inspect, average time to resolve, open reports per building (bars), reports by status, open high-priority reports. |
| FR-09 | AI triage, safety hazards first | Priority badge on every report, banner "set automatically by AI triage". Staff list shows high-priority reports in their own section first. Admin list is sorted by priority. |
| FR-10 | Weekly AI summaries | `AdminSummariesScreen`: list of weekly summaries, button to generate one now, badge "AI written" or "Template". |
| FR-11 | Accept reports when AI is down | Reports are created with default Medium priority and a visible note "AI triage was unavailable". Admin dashboard shows a banner. In demo mode, switch it on and off in **Profile > Demo tools**. |

## Screens by role

**Everyone:** Login, Report detail (timeline, details, actions that fit the role), Alerts, Profile (sign out).

**Student:** Home (big "New report" button, counts, latest reports), New report (3-step wizard and success screen), My reports (status filter chips),
Edit report.

**Maintenance staff:** My tasks (Open and Resolved tabs, "Safety first" section, quick action button on each card), Alerts.

**Administrator:** Dashboard, All reports (status and priority filters, reporter's name), Weekly summaries, can edit and delete any report.

## Interface decisions

- **Icon-first selection.** Buildings, items and problem types are large tiles with an icon and a short label, so a report takes about
  five taps. Safety-critical items use a red icon so they stand out. Icons are chosen by item name and category (`lib/labels.ts`).
- **Never colour alone.** Status and priority are shown as badges with an icon and a word. Every tile, button and badge has an
  accessibility label.
- **Clear errors.** Server problems are shown in plain sentences (`describeApiError`), with the exact field message for validation
  errors. A missing network shows "Cannot connect" with a "Try again" button.
- **Hide existence of other people's reports.** The app shows "Report not found" for reports that belong to someone else, exactly as the API does.
- **Confirmations for irreversible actions** (withdraw, delete, resolve). On the web the browser's confirm dialog is used because
  `Alert.alert` does not work there.
- **Web layout.** Same screens on a wide window: centred column with a maximum width, tab bar at the bottom.

## Known limits of this layer

- Mock data is per app session. It is not shared between two phones or two browser tabs; cross-user effects (a student creates a report,
  staff receive it) appear after switching accounts on the same app instance, and become live with the real backend.
- **Push notifications** need a real device and a development or production build (not the Android Expo Go app, and not simulators). Until then the Alerts
  tab and the local notification show new reports while the app is open. The registration code is in place and only runs in `http` mode.
- Weekly summaries in demo mode are generated by a rule, not by a language model. The real text will come from GPT-4o-mini in the AI layer.
- Sign-out and token expiry: in `http` mode a 401 answer clears the saved token and returns to the login screen.

## How this layer was checked

- 37 automated logic tests (`npm test`): all mock backend rules, validation, formatting helpers.
- The HTTP client was run against the Assignment 2 API prototype: list, create, duplicate (409), validation (400), ownership (404),
  update, status workflow, delete, metrics, missing token (401) and an unreachable server.
- TypeScript check of the project's own code, and a full click-through of every screen for all three roles in a browser harness
  (light and dark, phone and wide layout) without console errors.
- Not possible in the build environment: `npm install` of Expo itself and running on a real device. The first `npm install` and
  `npx expo install --fix` on your machine are therefore the first real run of the Expo toolchain. See Troubleshooting in the README if anything differs.

## The campus in the app (buildings, floors, places, items)

The report screens read the campus from the API (`GET /buildings`, then `GET /inventory-items?space=`), so new buildings, rooms and items appear without
changing the app. In mock mode the same data comes from `src/api/mock/catalog.ts` (keep it in step with the backend: Flyway migration `V4__campus_structure.sql`
and `CampusCatalog.java`).

- Six buildings: A, B, C (canteen), D, E, L (library). Floors -1, 1, 2, 3 everywhere except C (floors 1 and 2).
- Places: the general area of every floor ("Floor 2"), the main auditoriums of E and C, the cafeterias of B (floor -1), E (floor 1) and C (floor 1),
  the coffee shops of L and C. Places without a known floor appear under "Other places".
- Items: sofa, chair, desk, plug socket, window, light, switch, whiteboard, smartboard, stairs, camera, air conditioner (halls: the eight that make sense in a hall).
  Microphones exist as an item kind but are not placed yet (rooms unknown). Stairs are safety-critical (always high priority).
- Picker: `BuildingPicker` (tiles) -> `PlacePicker` (floor chips, then place tiles; a floor with one place selects it) -> `ItemGrid` (12 or fewer tiles).
  When rooms are added, they appear as extra places on their floor.
