# Working on CampusCare together

Team 13, CSCI 3509. These rules are short on purpose.

## The flow

1. **Pick or open an issue** (what and why, "done when ...").
2. **Branch from `main`:** `git switch main; git pull; git switch -c feature/short-name`
   (`fix/...` for a bug, `docs/...` for text only).
3. **Small commits** with a message that says what changed in the imperative: `Add test alert endpoint`, `Fix duplicate check for edited reports`.
4. **Run the tests before you push:** `mvn test` (see the README). New behavior needs a test.
5. **Push and open a pull request** into `main`. The template lists the checks. CI runs on it and must be green.
6. **One teammate reviews** and merges (squash is fine). Nobody pushes directly to `main`; see docs/GITHUB.md for the branch protection setting.
7. Delete the branch after the merge.

## Rules of the code

- **Database:** never edit a migration that is already on `main`. Add the next one (`V4__what_it_does.sql`). See docs/DATABASE.md.
- **API:** every endpoint has `@Operation` text and an entry in docs/API_CONTRACT.md. The frontend depends on that contract, so a change of an answer shape needs the frontend change in the same week.
- **Rules without Spring:** business rules that can be written as plain Java go to `rules/` (or `ai/`, `monitoring/`), where they are unit tested quickly.
- **Errors** are never shown with internal details to the client; they are logged (docs/MONITORING.md).

## Secrets

**Never commit** the OpenAI key, the Telegram bot token, `JWT_SECRET`, passwords or a `.env` file. They go into environment variables or `.env` (which is in `.gitignore`).
If a secret was committed by mistake, it counts as leaked even after you delete it: revoke it (OpenAI dashboard, BotFather `/revoke`), create a new one, and tell the team.
