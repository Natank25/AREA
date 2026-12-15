# Backend

## Prerequisites

- JDK 25. The project uses the Java 25 toolchain.
- Docker Engine or Docker Desktop, running, for tests. The test suite starts PostgreSQL with Testcontainers using the `postgres:latest` image.
- No separate Gradle installation is needed; the Gradle wrapper uses Gradle 9.9.3.

## Commands

Run the application:

```bash
./gradlew bootRun
```

The default runtime profile is `api`, so this starts the API skeleton. The `api` profile exposes `GET /api/v1/ping`, `GET /api/v1/health`, `GET /api/v1/catalog`, `GET /api/v1/oidc/providers` and local account routes `POST /api/v1/auth/register`, `/login` and `/logout`. Registration activates the account immediately, hashes its password and returns only the user ID and username. Login returns a 30-day Bearer token; only its hash is stored. Logout requires that token and revokes its session. Passwords must be 8–72 characters and no more than 72 UTF-8 bytes. OIDC providers are configured under `area.auth.oidc.providers.<id>` with `name`, `issuer-uri`, `client-id` and `client-secret`; supply the client secret through environment variables, never source control. For example, configure `area.auth.oidc.providers.google.name=Google`, `area.auth.oidc.providers.google.issuer-uri=https://accounts.google.com`, `area.auth.oidc.providers.google.client-id=${OIDC_GOOGLE_CLIENT_ID}` and `area.auth.oidc.providers.google.client-secret=${OIDC_GOOGLE_CLIENT_SECRET}`. Register the callback URL `https://<public-api-host>/api/v1/auth/oidc/google/callback` with the identity provider. `GET /api/v1/auth/oidc/google/login?redirectUri=<client-uri>` starts sign-in in the browser. The callback sends the user back to `redirectUri` with a one-time `code` (or an `error`), and the client exchanges that code at `POST /api/v1/auth/oidc/exchange` for the same 30-day AREA Bearer token as local login. The code expires after 60 seconds and works once, so the token never appears in a URL; provider tokens are not returned or stored. The health route returns only the aggregate health status and responds with `503` when it is not `UP`, the catalog lists configured services with their actions, reactions and parameters, and the OIDC providers route lists active providers without exposing credentials. Every route requires a valid `Authorization: Bearer <token>` except the public ones listed in `ApiSecurityConfiguration` (ping, health, OpenAPI and Swagger UI, catalogue, OIDC providers, registration, login, the OIDC sign-in flow and the provider callbacks), so a new route is protected unless it is deliberately added to that list. A test checks every documented route against that list.

OAuth connections use a separate configuration under `area.connections.oauth.<service>`, because service scopes and credentials differ from AREA sign-in. Configure `authorization-uri`, `token-uri`, `redirect-uri`, `client-id`, `client-secret` and `scopes`; the redirect URI must be registered with the provider and use HTTPS, except on a loopback host (`localhost`, `127.0.0.1`, `[::1]`), where plain HTTP is accepted for local development. The local default is `http://localhost:8080/api/v1/connections/google/callback`, served directly by the API. For Google, use `https://accounts.google.com/o/oauth2/v2/auth` and `https://oauth2.googleapis.com/token`, and register `https://<public-api-host>/api/v1/connections/google/callback`. Set client credentials through environment variables and provide `area.connections.encryption-key=${AREA_CONNECTIONS_ENCRYPTION_KEY}`, where `AREA_CONNECTIONS_ENCRYPTION_KEY` is a Base64-encoded 32-byte key (generate one with `openssl rand -base64 32`). Service access/refresh tokens and short-lived PKCE verifiers are encrypted with AES-256-GCM before database storage; OAuth state is one-time, expires after ten minutes, and is stored hashed. Back up the encryption key securely: losing or rotating it without re-encrypting stored credentials makes existing service connections unusable. `GET /api/v1/connections/{service}/authorize?redirectUri=<client-uri>` returns the provider URL as JSON (`authorizationUrl`) for the client to open; the callback then sends the user back to `redirectUri` with `service` and either a one-time `code` or an `error` code. The client posts that code with its Bearer token to `POST /api/v1/connections/{service}/exchange` within 60 seconds to attach the service; only the account that started the authorization can complete it, so the browser that reaches the callback never decides which account gets the tokens.

Both browser flows only send users back to client addresses listed in `area.clients.redirect-uris`. Compose defaults this to `http://localhost:5173/oauth/done` for local MVP testing, so no redirect URI setup is needed in `.env`. Deployments can override it with the web app's exact HTTPS callback URI using the comma-separated `AREA_CLIENTS_REDIRECT_URIS` environment variable. A `redirectUri` must match an entry exactly; when it is omitted, the first entry is used.

Example provider properties (use the scopes the application actually needs):

```properties
area.connections.encryption-key=${AREA_CONNECTIONS_ENCRYPTION_KEY}
area.connections.oauth.google.authorization-uri=https://accounts.google.com/o/oauth2/v2/auth
area.connections.oauth.google.token-uri=https://oauth2.googleapis.com/token
area.connections.oauth.google.redirect-uri=https://<public-api-host>/api/v1/connections/google/callback
area.connections.oauth.google.client-id=${GOOGLE_CLIENT_ID}
area.connections.oauth.google.client-secret=${GOOGLE_CLIENT_SECRET}
area.connections.oauth.google.scopes[0]=https://www.googleapis.com/auth/gmail.send
area.connections.oauth.google.authorization-parameters.access_type=offline
```

The application configures this Google send scope by default. An AREA user signs in to AREA, adds the Google email action in the web app, then clicks **Connect Google** and authenticates on Google's own authorization page. AREA never asks for or stores the user's Google password. The Google OAuth client ID/secret, callback URI and token-encryption key are application-level server configuration (`GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GOOGLE_OAUTH_REDIRECT_URI` and `AREA_CONNECTIONS_ENCRYPTION_KEY` in Compose), not the user's Google credentials. Register the callback URI in the Google OAuth client and allow the Gmail send scope in its consent screen. The worker shares the encryption key and OAuth client credentials so it can refresh expiring access tokens. OIDC sign-in only identifies the AREA user; this separate OAuth consent grants Gmail permission.

Start the worker explicitly:

```bash
./gradlew bootRun --args='--spring.profiles.active=worker'
```

Exactly one runtime profile (`api` or `worker`) must be active. A custom profile such as `test` must be combined with one runtime profile, for example `--spring.profiles.active=test,api`; `test` alone and simultaneous `api,worker` activation fail at startup. The worker retains Spring Security's default behavior and currently has no application-owned HTTP handlers.

## Runtime configuration

- Database migrations are immutable once applied. Add a new versioned migration for schema changes; do not edit an existing migration.
- Virtual threads are enabled with `spring.threads.virtual.enabled=true`.
- The effective scheduler concurrency limit is `spring.task.scheduling.simple.concurrency-limit=8`; `spring.task.scheduling.pool.size` does not configure the virtual-thread scheduler.
- The worker runs two independent loops, each every `area.worker.poll-interval` (default `PT1S`). `TriggerWorker` fires the triggers that are due (today the timer triggers; each `ScheduledTrigger`, such as `timer.every`, computes its next run from its node config) and queues their executions. A trigger that fails to fire is tried again one minute later, so it does not hold up the other due triggers. `ExecutionWorker` claims queued jobs and runs up to `area.worker.concurrency` of them at once (default `4`). When the worker stops, it claims no new job and gives the running ones `area.worker.shutdown-grace` (default `PT5S`) to finish; a job still running after that records no failure and is taken again once its lease expires. Keep the grace period below the time the container is given to stop. Per-workflow settings (step timeout, lease, retries) are columns of `workflow.workflow_versions` with database defaults.
- The management server listens separately on port `8081` and exposes health and info; liveness and readiness probes are enabled. The worker's main application port must remain internal and unpublished in deployments; publish only the management port for health checks.
- Flyway runs only in the `api` profile. The worker validates the schema at startup, so it must start after the API has applied the migrations (Compose waits for the API to be healthy).
- The API profile enables OpenAPI and Swagger UI. The worker disables both documentation endpoints and retains Spring Security's default behavior.

## Package boundaries

Feature areas are Java packages under `io.github.natank25.backend`: `auth`, `connections`, `catalog`, `connectors`, `workflow`, `hooks`, `execution` and `common`. Runtime entry points live in `api` and `worker`. ArchUnit tests enforce two rules:

- `workflow` and `execution` may use the `Connector` contract in `connectors`, but not the implementations in `connectors.<service>` subpackages.
- Feature packages must not depend on `api` or `worker`.

Run the tests (requires Docker):

```bash
./gradlew test
```

For formatting Java code in IntelliJ IDEA, install the Open Java Format plugin. Before pushing, apply the project’s Java formatting rules:

```bash
./gradlew spotlessApply
```

Build the project (includes tests, and therefore requires Docker):

```bash
./gradlew build
```

## Continuous integration

The [Backend CI](../.github/workflows/backend.yml) workflow runs on every push and pull request that changes `backend/**`, the root `docker-compose.yml` or the workflow itself. It must pass before a pull request can be merged into `main`. It needs no secrets, so pull requests from forks run it too.

The pipeline:

1. Validates the root Compose file with `docker compose config`, using `.env.example` as `.env`.
2. Validates the Gradle wrapper, then checks formatting with `./gradlew spotlessCheck`.
3. Runs `./gradlew check`, including the Testcontainers integration tests.
4. Builds the jar with `./gradlew bootJar` and the Docker image, without pushing it.

When tests fail, their reports are uploaded as the `backend-test-reports` artifact of the run.

Run the same checks locally before pushing, from `backend/`:

```bash
./gradlew spotlessApply   # fix formatting
./gradlew check           # formatting check and tests (requires Docker)
./gradlew build           # check plus the application jar
```

From the repository root, validate the Compose file with `docker compose --env-file .env.example config --quiet`.

The formatter versions are pinned in `build.gradle`, so local and CI results match.

### Clearing the Gradle cache

If a build fails with corrupted cache errors, clear the local cache:

```bash
./gradlew --stop
rm -rf ~/.gradle/caches
```

In CI, delete the Gradle entries under the repository's **Actions → Caches** page, then re-run the workflow.
