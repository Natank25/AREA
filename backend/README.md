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
