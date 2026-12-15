# CampusCare Frontend (React Native with Expo)

Mobile and web app for **CampusCare: University Inventory & Maintenance Reporting System**
(CSCI 3509 Intro to Software Engineering, Team 13: Mahmud Aliyev and Kamal Mustafayev).

This is **layer 1 of 6** (Frontend/UI). The backend does not exist yet, so by default the app runs on
**built-in demo data** that follows the same rules as the real API will. When the Spring Boot backend is
ready, one setting in `.env` switches the app to it. No screen needs to change.

| One codebase runs on | Used by |
|---|---|
| Android and iOS (Expo Go or a build) | Students on the go, maintenance staff |
| Web browser (React Native Web) | Administrators, maintenance staff at a desk |

## What you can do in the app

| Role | Main screens |
|---|---|
| **Student** | Report an issue in 3 icon steps (where: building, floor and place; what: the item; broken/missing), no typing needed. My reports with progress timeline. Edit or withdraw while pending. Alerts about status changes. |
| **Maintenance staff** | Task list for their buildings with high-priority safety hazards first. Start inspection and Mark as resolved buttons. Alerts for newly routed reports. |
| **Administrator** | Dashboard (average time to inspect, average time to resolve, open reports per building). All reports with filters. AI weekly summaries. |

Every requirement FR-01 to FR-11 that belongs to the UI is listed with its screen in [docs/FRONTEND.md](docs/FRONTEND.md).

## Requirements

- **Node.js 20 or newer** (22 LTS recommended): <https://nodejs.org>
- **Expo Go** on your phone, from the App Store or Google Play. Use the **latest version**: this project uses
  **Expo SDK 58**, and Expo Go only opens projects of the SDK it supports.
- Or just a web browser (no phone needed).

## Run it (Windows PowerShell, macOS and Linux use the same commands)

```powershell
cd campuscare-frontend
npm install
npx expo install --fix      # aligns every package with Expo SDK 58 (see the note below)
npx expo start
```

Then, in the terminal that shows the QR code:

- press **`w`** to open the app in your browser, or
- scan the QR code with **Expo Go** (Android: inside Expo Go; iPhone: with the Camera app). The phone and the
  computer must be on the same Wi-Fi.
- press **`a`** (Android emulator) or **`i`** (iOS simulator, macOS only) if you have those installed.

> **Why `npx expo install --fix`?** `package.json` lists the Expo packages without fixed versions
> (`"*"`), because every Expo SDK needs its own matching versions. The command above installs exactly the
> versions SDK 58 expects and rewrites `package.json` with them. Commit that updated `package.json` and
> `package-lock.json` so everyone in the team gets identical versions.

### Sign in with a demo account

The login screen lists the demo accounts. Tap one to sign in. Password for all of them: `campus123`.

| Account | Role | Notes |
|---|---|---|
| `student.a@campus.edu` | Student | Has 3 reports |
| `student.b@campus.edu` | Student | Has 4 reports |
| `staff.1@campus.edu` | Maintenance staff | Buildings A and B |
| `staff.2@campus.edu` | Maintenance staff | Building C (not in the quick list, type it in) |
| `staff.3@campus.edu` | Maintenance staff | Buildings D, E and L (not in the quick list, type it in) |
| `admin@campus.edu` | Administrator | Dashboard and summaries |

### A 3-minute tour

1. Sign in as **Aysel Student**, tap **New report**, choose **Building A**, **Floor 2**, **Stairs**, **Broken**, and send.
   The result shows **High priority** (safety item) and that **Farid Maintenance** was notified.
2. Send the same report again: you get a clear "already have an open report" message (duplicate detection).
3. Open **My reports**, open the **Light** report, then **Edit report** or **Withdraw report** (only while pending).
4. **Sign out**, sign in as **Farid Maintenance**. The new report is first in **My tasks**. Tap **Start inspection**, then **Mark as resolved**.
   Check **Alerts** for the notification.
5. Sign in as **Admin Office**. The **Dashboard** shows the measured inspection and resolution times. Open **Summaries** and generate one.
6. In **Profile > Demo tools** switch **AI service available** off, then create a report as a student: it is still accepted with
   **Medium** priority (FR-11), and the admin dashboard shows a warning banner.

The demo data lives in memory: closing the app (or reloading the web page) restores the original data. In
**Profile > Demo tools** you can reset it at any time.

## Connect to the real backend later

```powershell
copy .env.example .env      # macOS/Linux: cp .env.example .env
```

Edit `.env`:

```
EXPO_PUBLIC_API_MODE=http
EXPO_PUBLIC_API_URL=http://localhost:8080/api/v1
```

Restart `npx expo start` (use `npx expo start --clear` if the old value seems to stick). What the backend has to provide is
written down in [docs/API_CONTRACT.md](docs/API_CONTRACT.md). It extends the REST API you already built for Assignment 2,
and the HTTP client in `src/api/http.ts` was tested against that prototype.

Address to use for `EXPO_PUBLIC_API_URL`:

| App runs on | Address |
|---|---|
| Web browser or iOS simulator | `http://localhost:8080/api/v1` |
| Android emulator | `http://10.0.2.2:8080/api/v1` |
| Real phone | `http://<your computer's IP>:8080/api/v1` (for example `http://192.168.1.20:8080/api/v1`) |

## Commands

| Command | What it does |
|---|---|
| `npm start` | Start the Expo dev server |
| `npm run web` | Start and open in the browser |
| `npm test` | Run 37 logic tests (mock backend rules, validation, formatting) |
| `npm run typecheck` | TypeScript check of the whole project |
| `npm run doctor` | `expo-doctor` checks the project setup and package versions |

## Project structure

```
app/                  Screens' URLs (Expo Router). Each file only connects a URL to a screen.
  login.tsx
  student/  staff/  admin/       Tab screens for each role (+ _layout.tsx with the tab bar and role guard)
  report/new.tsx, [id]/index.tsx, [id]/edit.tsx
src/
  screens/            The real screens (one file per screen)
  components/         Reusable UI: buttons, cards, badges, icon tiles, charts, timeline, text field
  api/
    client.ts         The ApiClient interface every screen uses
    types.ts          Report, User, Metrics, ... shared types
    mock/             In-memory demo backend (seed data, mock AI triage, business rules)
    http.ts           Real REST client (fetch + JWT)
  auth/               Login state, JWT storage, role guard
  notifications/      Unread counter, local and push notifications (FR-07)
  hooks/useQuery.ts   Loads data, refreshes when a screen is shown again
  lib/                Labels and icons, formatting, validation, confirm dialog
  theme/              Colors (light and dark), spacing
docs/
  FRONTEND.md         Architecture, screen map and requirement traceability
  API_CONTRACT.md     Every endpoint, request and response the backend must provide
```

## Troubleshooting

| Problem | Fix |
|---|---|
| `npm.ps1 cannot be loaded because running scripts is disabled` | In PowerShell run `Set-ExecutionPolicy -Scope Process Bypass`, or use `npm.cmd` and `npx.cmd` instead of `npm` and `npx`. |
| Expo Go says the project is incompatible or "SDK version" | Update Expo Go to the latest version from the store. This project is Expo SDK 58. |
| The phone cannot open the app | Use the same Wi-Fi as the computer, or run `npx expo start --tunnel`. |
| Red error about a missing or mismatched package | Run `npx expo install --fix`, then `npx expo start --clear`. `npm run doctor` shows what is wrong. |
| Changed `.env` but nothing changed | Stop the server and start it again with `npx expo start --clear`. |
| In http mode every screen says "Cannot connect" | The backend is not running, or the address in `EXPO_PUBLIC_API_URL` is wrong for where the app runs (see the table above). |

## Next layers

After the frontend is accepted, the next layers will be built in this order: Backend (Spring Boot 3 with Spring Security and JWT),
Database (PostgreSQL), AI service (GPT-4o-mini), Monitoring and alerting (Actuator, Logback, Telegram), and the Docker, Swagger and GitHub setup.
