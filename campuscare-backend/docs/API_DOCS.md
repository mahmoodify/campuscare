# API documentation (Swagger UI and OpenAPI)

The backend describes itself, so the documentation is always the same as the code. It uses **Springdoc OpenAPI** (version 2.8.x, the line for Spring Boot 3).

| Address | What |
|---|---|
| http://localhost:8080/swagger-ui.html | Swagger UI: read every endpoint and **try it** in the browser |
| http://localhost:8080/v3/api-docs | The OpenAPI 3 description as JSON (for Postman, code generators, API linters) |
| http://localhost:8080/v3/api-docs.yaml | The same as YAML |

Both are public (no token is needed to read the documentation). Calling the endpoints from the page still needs a token, as described next.

## Try it in 1 minute

1. Open `/swagger-ui.html`, open **Authentication, POST /api/v1/auth/login** and click **Try it out**. The example body is already filled in (`student.a@campus.edu` / `campus123`); click **Execute**.
2. Copy the `token` from the answer (without quotes).
3. Click **Authorize** (top right), paste the token, click **Authorize** and **Close**. The page remembers it after a reload.
4. Now every endpoint works as that user. Try **Reports, GET /api/v1/reports**, or create a report with **POST /api/v1/reports** (example: item `2`, issue `BROKEN`).
5. To see the other roles, authorize again with `staff.1@campus.edu` (maintenance staff for Buildings A and B: sees the reports of those buildings and can move them to `IN_PROGRESS` and `RESOLVED`) or `admin@campus.edu` (dashboard numbers, weekly summaries, system status, test alert).

An endpoint that your role may not use answers 403, and the padlock icon of the endpoint shows that it needs a token. Only the login is open.

## What is documented

- **20 endpoints in 7 groups** (Authentication, Buildings, Inventory, Reports, Notifications, Administration, Demo), each with a title and a description of who may call it, what it does and which special errors it gives (404 and 409 cases).
- **The parameters** of the lists (`status`, `priority`, `issueType`, `sort`, `page`, `perPage`, `building`) and **examples** for every request body.
- **The standard answers** of every endpoint: 400 (input), 401 (no or bad token), 403 (role not allowed), 500, all with the same error body `{ success: false, error: { code, message, details } }`, and the success envelope `{ success, message, data, meta }`.
- **The JWT button** (HTTP bearer scheme).
- The Actuator endpoints (`/actuator/...`, see [MONITORING.md](MONITORING.md)) are **not** part of this document. They are an operations interface, not the application API.

The hand-written contract with all rules is [API_CONTRACT.md](API_CONTRACT.md); this page is generated from the code.

## Keeping it complete

The test `OpenApiIntegrationTest` walks through **every endpoint that the application really has** and fails if one is missing from the document, or has no title, description, tag or standard answers, or if anything except the login is documented as not needing a token.
So when you add an endpoint: give the controller method `@Operation(summary = "...", description = "...")` (the class already has its `@Tag`), run `mvn test`, and it appears in Swagger UI.

## Switching it off

A public server does not have to publish its API description. Set `DOCS_ENABLED=false` (environment variable or `.env` for Docker): `/swagger-ui.html` and `/v3/api-docs` then answer 404 and the API itself is unchanged. The test `OpenApiDisabledIntegrationTest` checks this.

## Using the document elsewhere

- **Postman:** Import, Link, `http://localhost:8080/v3/api-docs`. The collection gets all endpoints, the examples and the bearer authorization.
- **Code generation** (for example a typed client for the app): `npx @openapitools/openapi-generator-cli generate -i http://localhost:8080/v3/api-docs -g typescript-fetch -o generated`. The Expo app currently uses its own small client, so this is optional.

## Not verified here

The Springdoc library could not be downloaded in the environment where this was written (no access to Maven Central), so the documentation page was **never started**. What was checked: the code compiles against the library's annotations as far as a source check can tell, every text was compared with the code (enum values, limits, roles, error codes), and the tests are written. Your first `mvn test` runs them; if one fails, send the output. A version check was made: 2.8.10 exists and is built for Spring Boot 3.5.
