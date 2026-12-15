# GitHub setup

What is already in the project for GitHub, and the steps to put it online. The commands are for PowerShell on Windows.

| File | What it does |
|---|---|
| `.gitignore` | Keeps `target/`, `logs/`, `.env`, IDE files out of the repository |
| `.gitattributes` | Fixes the line endings (Windows and Linux/Docker disagree otherwise) |
| `.github/workflows/ci.yml` | **CI**: three checks on every push to `main` and every pull request (below) |
| `.github/dependabot.yml` | Weekly pull requests when a library, the Docker images or an Action has a new version |
| `.github/pull_request_template.md`, `ISSUE_TEMPLATE/` | A checklist for pull requests; forms for bugs and feature ideas |
| `CONTRIBUTING.md` | The team's working rules: branches, commits, reviews, secrets |
| `SECURITY.md` | Whom to tell about a security problem |

## 1. First upload (once)

1. Install Git for Windows. Tell it who you are (this name appears on your commits):

   ```powershell
   git config --global user.name "Your Name"
   git config --global user.email "you@example.com"
   ```
2. Unzip the project and open PowerShell in the folder `campuscare-backend`:

   ```powershell
   git init -b main
   git status          # check the list: there must be NO .env, no target\ and no logs\ folder
   git add .
   git commit -m "Initial commit: CampusCare backend"
   ```
3. On github.com: **New repository**, name `campuscare-backend`, choose **Private** (it is a course project; you can open it later), and leave "Add a README / .gitignore / license" **unchecked** (the project has them). Then **Settings, Collaborators** and add your teammate and, if wanted, the instructor.
4. Connect and upload (replace `YOUR-USER`):

   ```powershell
   git remote add origin https://github.com/YOUR-USER/campuscare-backend.git
   git push -u origin main
   ```

   A browser window asks you to sign in (Git Credential Manager). Open the **Actions** tab: the first CI run starts by itself.
5. Optional: put the status badge at the top of `README.md`:
   `![CI](https://github.com/YOUR-USER/campuscare-backend/actions/workflows/ci.yml/badge.svg)`

The license is the team's decision and is not chosen here. If the repository becomes public, add a `LICENSE` file first (GitHub's "Add file, Create new file, LICENSE" offers templates).

## 2. What CI checks

| Job (name in the check list) | What it does |
|---|---|
| **Backend tests (Maven)** | Java 17, `mvn -B verify`: the unit tests, the API tests on H2, the Swagger tests and, because the GitHub runner has Docker, the same API tests on a real PostgreSQL (Testcontainers). |
| **Watchdog tests (Node)** | `node --test monitoring/watchdog.test.mjs` |
| **Docker image and compose file** | `docker compose config` for all profiles and `docker build` of the backend image |

A red cross on a pull request means do not merge yet: open the run, open the failed step, read the last lines. The same commands work on your computer (`mvn verify`, `docker build .`).
The Maven libraries are cached between runs, so later runs are faster.

## 3. Protect `main` (recommended)

In the repository: **Settings, Branches, Add branch protection rule** (or **Rules, Rulesets**), branch name `main`:

- **Require a pull request before merging** (with 1 approval, so a teammate reads every change)
- **Require status checks to pass:** select *Backend tests (Maven)*, *Watchdog tests (Node)*, *Docker image and compose file* (they appear in the list after the first CI run)

As far as I know, GitHub offers branch protection for **private** repositories only with a paid plan; students can get it free through the GitHub Student Developer Pack (GitHub Education). If it is not offered to you, agree on the rule inside the team (CONTRIBUTING.md) or make the repository public after checking that it contains no secret.

## 4. Every day

```powershell
git switch main; git pull
git switch -c feature/short-name
# ... change files, run mvn test ...
git add .; git commit -m "Add something"
git push -u origin feature/short-name     # then click "Compare & pull request" on github.com
```

A version for a hand-in or a demo: `git tag v1.0.0; git push origin v1.0.0`, then on github.com **Releases, Draft a new release**.

Never commit a key, a token, `JWT_SECRET` or a `.env` file. If it happens anyway, treat the secret as leaked: revoke it and create a new one (CONTRIBUTING.md).

## 5. The frontend repository

Do the same with the Expo app: a second repository `campuscare-frontend` (its own `.gitignore` is included). Its CI is short; save this as `.github/workflows/ci.yml` in that repository:

```yaml
name: CI
on:
  push:
    branches: [main]
  pull_request:
permissions:
  contents: read
jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v6
      - uses: actions/setup-node@v6
        with:
          node-version: "22"
      - run: npm install
      - run: npm run typecheck
      - run: npm test
```

The frontend has no `package-lock.json` yet. After the first `npm install`, commit the generated `package-lock.json` and change the CI step to `npm ci`, so everybody (and CI) gets exactly the same library versions.
Only `npm test` (28 tests) was run for the frontend in the environment where it was written; the type check ran there with stand-ins for the Expo packages, so if `npm run typecheck` fails in CI, send the output.

## What was verified

The YAML files of the workflow, Dependabot and Compose were parsed, and the Compose file with all profiles was checked with `docker compose config`. **The workflows never ran** (no access to GitHub from here). Versions of the Actions were looked up: `actions/checkout` v6, `actions/setup-node` v6 and `actions/setup-java` v6 exist. If the first CI run fails, the log of the failed step shows why; send it and it will be fixed.
