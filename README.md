# AREA

[![Backend CI](https://github.com/Natank25/AREA/actions/workflows/backend.yml/badge.svg)](https://github.com/Natank25/AREA/actions/workflows/backend.yml)

## Run the backend stack locally

Requirements: Docker with the Compose plugin. From the repository root, create a local environment file and set a non-default PostgreSQL password:

```sh
cp .env.example .env
```

Edit `.env` as needed. `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, and `AREA_APP_DB_PASSWORD` (password of the `area_app` role used by the API and workers) are required; `API_PORT` and `MANAGEMENT_PORT` default to `8080` and `8081`. The `.env` file is ignored by Git.

Build the backend image and start PostgreSQL, the API, and a worker:

```sh
docker compose up --build
```

The API uses the `api` Spring profile and runs Flyway migrations after PostgreSQL is healthy. Workers use the `worker` profile and wait for the API readiness check, so migrations finish before workers start.

### Endpoints

- Swagger UI: <http://localhost:8080/api/docs>
- API OpenAPI document: <http://localhost:8080/api/openapi.json>
- Readiness probe: <http://localhost:8081/actuator/health/readiness>
- Liveness probe: <http://localhost:8081/actuator/health/liveness>
- Web client: <http://localhost:8082>
- API through the proxy: <http://localhost:8082/api/openapi.json>

Set `API_PORT` or `MANAGEMENT_PORT` in `.env` to change the corresponding host port. The application ports inside the Compose network remain `8080` and `8081`.
Set `PROXY_PORT` in `.env` to change the port of the web client. The default is `8082`.

### Connect a Service with OAuth2

A user connects a Service, such as Google, from the **Services** page of the web client.
Do these steps one time before the first connection:

1. Make a key that encrypts the tokens of the Services, and put it in `AREA_CONNECTIONS_ENCRYPTION_KEY` in `.env`:

   ```sh
   openssl rand -base64 32
   ```

2. In the Google Cloud console, make an OAuth client of the type "Web application".
3. Add this authorized redirect URI to the OAuth client: `http://127.0.0.1:8082/api/v1/connections/google/callback`.
4. While the consent screen is in test mode, add the Google account of each user as a test user.
5. Put the client ID and the client secret in `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in `.env`.
6. Start the stack again with `docker compose up -d`.

`AREA_CLIENTS_REDIRECT_URIS` lists the client pages that the server can send the user back to.
The server refuses a page that is not in the list. `.env.example` lists the web client on ports `8082` and `5173`.
Open the web client with an address of this list: `localhost` and `127.0.0.1` are two different addresses.

### Scale workers

Start three worker replicas (workers have no published host ports):

```sh
docker compose up --build --scale server-worker=3
```

### Stop and reset

Stop and remove the containers while preserving PostgreSQL data:

```sh
docker compose down
```

Start again with `docker compose up --build`; the named PostgreSQL volume retains its data. To delete the database data as well:

```sh
docker compose down -v
```

