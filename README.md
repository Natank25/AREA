# AREA

[![Backend CI](https://github.com/Natank25/AREA/actions/workflows/backend.yml/badge.svg)](https://github.com/Natank25/AREA/actions/workflows/backend.yml)
[![Web CI](https://github.com/Natank25/AREA/actions/workflows/web.yml/badge.svg)](https://github.com/Natank25/AREA/actions/workflows/web.yml)
[![AI CI](https://github.com/Natank25/AREA/actions/workflows/ai.yml/badge.svg)](https://github.com/Natank25/AREA/actions/workflows/ai.yml)

AREA connects Services and runs Workflows for its users. A Workflow starts on an Action, can test a Condition,
and runs one or more Reactions. Example: every hour, check a value, then send a notification.

## Parts of AREA

| Part | Folder | Technology | Role |
| --- | --- | --- | --- |
| Application server | `backend/` | Java 25, Spring Boot, PostgreSQL | All the business logic, the API (`/api/v1`) and the workers that run the Workflows. |
| Web client | `web/` | React, Vite, TypeScript | Build, run and follow the Workflows. Connect the Services. |
| Mobile client | `mobile/` | Kotlin, Jetpack Compose | List, enable and disable the Workflows, and follow their Runs. |
| AI service | `ai/` | Python, FastAPI | Internal service for the AI blocks. Only the server calls it. |
| Proxy | `infra/traefik/` | Traefik | One address for the web client and the API. |

The documentation index is [docs/README.md](docs/README.md). To change the code, read [CONTRIBUTING.md](CONTRIBUTING.md).

## Set up AREA

### Requirements

- Git.
- Docker with the Compose plugin. Docker builds and runs the server, the web client and the AI service.
  You do not need Java, Node.js or Python for this.
- `openssl`, to make the keys and the passwords.

### Steps

1. Clone the repository and go into it:

   ```sh
   git clone git@github.com:Natank25/AREA.git
   cd AREA
   ```

2. Copy the example settings:

   ```sh
   cp .env.example .env
   ```

3. In `.env`, replace each `replace-me` value with a new password. You can make one with `openssl rand -base64 24`.
4. Make the key that encrypts the tokens of the Services, and put it in `AREA_CONNECTIONS_ENCRYPTION_KEY`:

   ```sh
   openssl rand -base64 32
   ```

5. Optional: make an OAuth client for each Service that you want to connect (see [Connect a Service with OAuth2](#connect-a-service-with-oauth2)).
6. Build and start the stack:

   ```sh
   docker compose up --build
   ```

7. Open the web client at <http://localhost:8082>, then make an account.

Git does not keep the `.env` file. Do not put a secret in another file.

### Settings in `.env`

| Variable | Required | Content |
| --- | --- | --- |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | yes | The database, and the account that creates the tables. |
| `AREA_APP_DB_PASSWORD` | yes | Password of the `area_app` database account. The API and the workers use it. |
| `API_PORT`, `MANAGEMENT_PORT` | no | Host ports of the API (`8080`) and of its health checks (`8081`). |
| `PROXY_PORT` | no | Host port of the web client and of the API through the proxy (`8082`). |
| `AREA_PUBLIC_URL` | for OAuth2 | Address where browsers reach the API. The server makes the callback addresses of the Services from it. |
| `AREA_CONNECTIONS_ENCRYPTION_KEY` | for OAuth2 | Base64 key of 32 bytes. It encrypts the tokens of the Services in the database. |
| `AREA_CLIENTS_REDIRECT_URIS` | for OAuth2 | Client pages where the server can send the user back after a connection. Separate them with commas. |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | for Google | The OAuth client of Google. |
| `AI_PROVIDER` | no | Provider of the AI service: `deterministic` (default) gives fixed answers and calls no model. |

Keep a copy of `AREA_CONNECTIONS_ENCRYPTION_KEY`. Without the same key, the server cannot read the stored tokens,
and the users must connect their Services again.

### Connect a Service with OAuth2

A user connects a Service, such as Google, from the **Services** page of the web client.
Do these steps one time before the first connection:

1. In the Google Cloud console, configure the OAuth consent screen with the type "External".
2. While the consent screen is in test mode, add the Google account of each user as a test user.
3. Make an OAuth client of the type "Web application".
4. Add this authorized redirect URI to the OAuth client: `http://127.0.0.1:8082/api/v1/connections/google/callback`.
5. Put the client ID and the client secret in `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in `.env`.
6. Start the stack again with `docker compose up -d`.

The server refuses a client page that is not in `AREA_CLIENTS_REDIRECT_URIS`.
`.env.example` lists the web client on ports `8082` and `5173`.
Open the web client with an address of this list: `localhost` and `127.0.0.1` are two different addresses.
Without HTTPS, Google accepts the callback only on the machine that runs the stack.

## Use AREA

### Addresses

| Address | Content |
| --- | --- |
| <http://localhost:8082> | Web client. |
| <http://localhost:8082/api/v1> | API through the proxy. The clients use this address. |
| <http://localhost:8080/api/docs> | Swagger UI of the API. |
| <http://localhost:8080/api/openapi.json> | OpenAPI description of the API. |
| <http://localhost:8080/api/v1/catalog> | Catalogue: the Services, Actions, Reactions and Conditions, with their parameters. |
| <http://localhost:8081/actuator/health/readiness> | Readiness check of the API. |

The public API is described in the Swagger UI and in [docs/architecture/api/api-routes.md](docs/architecture/api/api-routes.md).

### Use AREA from another device

1. Find the address of the machine on the network, for example with `ip a`.
2. On the other device, open `http://<address>:8082`.
3. In the mobile client, set the server address to `http://<address>:8082`.

OAuth2 connections stay on the machine that runs the stack (see above).

### Android app

Build the APK with Android Studio, or with JDK 17 or later and the Android SDK:

```sh
cd mobile
./gradlew assembleDebug
```

The APK is in `mobile/app/build/outputs/apk/debug/app-debug.apk`.

### Logs, workers and reset

Show the logs of one part, for example the API:

```sh
docker compose logs -f server-api
```

Start three worker replicas (the workers have no host port):

```sh
docker compose up --build --scale server-worker=3
```

Stop the stack and keep the data:

```sh
docker compose down
```

Stop the stack and delete the database:

```sh
docker compose down -v
```

## Develop

Each part has its own commands. The CI runs the same checks on each pull request.

| Part | Folder | Run | Check |
| --- | --- | --- | --- |
| Server | `backend/` | `./gradlew bootRun` (see [backend/README.md](backend/README.md)) | `./gradlew check` |
| Web client | `web/` | `npm ci`, then `npm run dev` (<http://localhost:5173>) | `npm run lint`, `npm test`, `npm run build` |
| AI service | `ai/` | `pip install -e '.[dev]'`, then `uvicorn app.main:app` (see [ai/README.md](ai/README.md)) | `ruff check .`, `pytest` |
| Mobile client | `mobile/` | Android Studio | `./gradlew build` |

`npm run dev` sends `/api` to the API on port `8080`. Start the server first with `docker compose up -d postgres server-api server-worker`.

## Epitech warning

This project was built for the Epitech curriculum. **Epitech students: do not copy this code for your own project.** Copying is forbidden at Epitech and is treated as cheating. Read it to learn if you want, but write your own.
