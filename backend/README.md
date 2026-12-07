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
