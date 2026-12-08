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

The default runtime profile is `api`, so this starts the API skeleton. The `api` profile exposes `GET /api/v1/ping` and temporarily permits all requests; replace this clearly marked skeleton policy with real authentication and authorization before production use. Real API security remains a follow-up.

Start the worker explicitly:

```bash
./gradlew bootRun --args='--spring.profiles.active=worker'
```

Exactly one runtime profile (`api` or `worker`) must be active. A custom profile such as `test` must be combined with one runtime profile, for example `--spring.profiles.active=test,api`; `test` alone and simultaneous `api,worker` activation fail at startup. The worker retains Spring Security's default behavior and currently has no application-owned HTTP handlers.

## Runtime configuration

- Virtual threads are enabled with `spring.threads.virtual.enabled=true`.
- The effective scheduler concurrency limit is `spring.task.scheduling.simple.concurrency-limit=8`; `spring.task.scheduling.pool.size` does not configure the virtual-thread scheduler.
- The worker placeholder logs every `area.worker.log-interval` (default `PT1M`).
- The management server listens separately on port `8081` and exposes health and info; liveness and readiness probes are enabled. The worker's main application port must remain internal and unpublished in deployments; publish only the management port for health checks.
- Flyway runs only in the `api` profile. The initial migration is a harmless baseline; the worker placeholder does not depend on database schema. Future schema-dependent worker jobs must wait for API migrations or fail clearly when the schema is unavailable.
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
